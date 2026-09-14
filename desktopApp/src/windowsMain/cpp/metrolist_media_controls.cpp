// Metrolist desktop Windows System Media Transport Controls bridge.
// This file is compiled only for the Windows package and keeps all WinRT
// objects on one MTA thread.

#ifndef _WIN32
#error "The Metrolist media controls bridge is Windows-only"
#endif

#ifndef NOMINMAX
#define NOMINMAX
#endif

#include <algorithm>
#include <condition_variable>
#include <mutex>
#include <optional>
#include <roapi.h>
#include <string>
#include <systemmediatransportcontrolsinterop.h>
#include <thread>
#include <windows.foundation.h>
#include <windows.h>
#include <windows.media.h>
#include <wrl.h>
#include <wrl/event.h>

#pragma comment(lib, "runtimeobject.lib")

using ABI::Windows::Foundation::ITypedEventHandler;
using ABI::Windows::Foundation::TimeSpan;
using ABI::Windows::Media::IMusicDisplayProperties;
using ABI::Windows::Media::IMusicDisplayProperties2;
using ABI::Windows::Media::IPlaybackPositionChangeRequestedEventArgs;
using ABI::Windows::Media::ISystemMediaTransportControls;
using ABI::Windows::Media::ISystemMediaTransportControls2;
using ABI::Windows::Media::ISystemMediaTransportControlsButtonPressedEventArgs;
using ABI::Windows::Media::ISystemMediaTransportControlsDisplayUpdater;
using ABI::Windows::Media::ISystemMediaTransportControlsTimelineProperties;
using ABI::Windows::Media::MediaPlaybackStatus;
using ABI::Windows::Media::MediaPlaybackStatus_Paused;
using ABI::Windows::Media::MediaPlaybackStatus_Playing;
using ABI::Windows::Media::MediaPlaybackStatus_Stopped;
using ABI::Windows::Media::MediaPlaybackType_Music;
using ABI::Windows::Media::PlaybackPositionChangeRequestedEventArgs;
using ABI::Windows::Media::SystemMediaTransportControls;
using ABI::Windows::Media::SystemMediaTransportControlsButton;
using ABI::Windows::Media::SystemMediaTransportControlsButton_FastForward;
using ABI::Windows::Media::SystemMediaTransportControlsButton_Next;
using ABI::Windows::Media::SystemMediaTransportControlsButton_Pause;
using ABI::Windows::Media::SystemMediaTransportControlsButton_Play;
using ABI::Windows::Media::SystemMediaTransportControlsButton_Previous;
using ABI::Windows::Media::SystemMediaTransportControlsButton_Rewind;
using ABI::Windows::Media::SystemMediaTransportControlsButton_Stop;
using ABI::Windows::Media::SystemMediaTransportControlsButtonPressedEventArgs;
using Microsoft::WRL::Callback;
using Microsoft::WRL::ComPtr;
using Microsoft::WRL::Wrappers::HStringReference;

using ButtonHandler =
    ITypedEventHandler<SystemMediaTransportControls *,
                       SystemMediaTransportControlsButtonPressedEventArgs *>;
using SeekHandler =
    ITypedEventHandler<SystemMediaTransportControls *,
                       PlaybackPositionChangeRequestedEventArgs *>;

extern "C" {
typedef void(__cdecl *ButtonCallback)(int button);
typedef void(__cdecl *SeekCallback)(long long positionMs);
}

namespace {

struct PendingUpdate {
  std::wstring title;
  std::wstring artist;
  std::wstring album;
  long long positionMs = 0;
  long long durationMs = 0;
  int status = 0; // 0 stopped, 1 playing, 2 paused
  bool controlsEnabled = false;
};

class Controller {
public:
  ~Controller() { Stop(); }

  int Start(HWND hwnd, ButtonCallback buttonCallback,
            SeekCallback seekCallback) {
    std::unique_lock lock(mutex_);
    if (thread_.joinable())
      return 1;
    hwnd_ = hwnd;
    buttonCallback_ = buttonCallback;
    seekCallback_ = seekCallback;
    stopRequested_ = false;
    ready_ = false;
    initialized_ = false;
    thread_ = std::thread(&Controller::Run, this);
    readyCondition_.wait(lock, [this] { return ready_; });
    if (!initialized_) {
      lock.unlock();
      thread_.join();
      return 0;
    }
    return 1;
  }

  void Stop() {
    {
      std::lock_guard lock(mutex_);
      if (!thread_.joinable())
        return;
      stopRequested_ = true;
    }
    updateCondition_.notify_one();
    thread_.join();
    std::lock_guard lock(mutex_);
    pendingUpdate_.reset();
    buttonCallback_ = nullptr;
    seekCallback_ = nullptr;
    hwnd_ = nullptr;
    initialized_ = false;
    ready_ = false;
  }

  void SetUpdate(const wchar_t *title, const wchar_t *artist,
                 const wchar_t *album, long long positionMs,
                 long long durationMs, int status, int controlsEnabled) {
    {
      std::lock_guard lock(mutex_);
      if (!thread_.joinable() || stopRequested_)
        return;
      pendingUpdate_ = PendingUpdate{title ? title : L"",
                                     artist ? artist : L"",
                                     album ? album : L"",
                                     positionMs < 0 ? 0 : positionMs,
                                     durationMs < 0 ? 0 : durationMs,
                                     status,
                                     controlsEnabled != 0};
    }
    updateCondition_.notify_one();
  }

private:
  void Run() {
    HRESULT apartmentResult = RoInitialize(RO_INIT_MULTITHREADED);
    bool apartmentInitialized =
        SUCCEEDED(apartmentResult) || apartmentResult == S_FALSE;
    const HRESULT controlsResult =
        apartmentInitialized ? InitializeControls() : E_FAIL;
    if (FAILED(controlsResult)) {
      CleanupControls();
      std::lock_guard lock(mutex_);
      initialized_ = false;
      ready_ = true;
      readyCondition_.notify_one();
      if (apartmentInitialized)
        RoUninitialize();
      return;
    }

    {
      std::lock_guard lock(mutex_);
      initialized_ = true;
      ready_ = true;
    }
    readyCondition_.notify_one();

    for (;;) {
      std::optional<PendingUpdate> update;
      {
        std::unique_lock lock(mutex_);
        updateCondition_.wait(lock, [this] {
          return stopRequested_ || pendingUpdate_.has_value();
        });
        if (stopRequested_)
          break;
        update = std::move(pendingUpdate_);
        pendingUpdate_.reset();
      }
      ApplyUpdate(*update);
    }

    CleanupControls();
    if (apartmentInitialized)
      RoUninitialize();
  }

  HRESULT InitializeControls() {
    HStringReference className(L"Windows.Media.SystemMediaTransportControls");
    ComPtr<IActivationFactory> factory;
    HRESULT hr =
        RoGetActivationFactory(className.Get(), IID_PPV_ARGS(&factory));
    if (FAILED(hr))
      return hr;

    ComPtr<ISystemMediaTransportControlsInterop> interop;
    hr = factory.As(&interop);
    if (FAILED(hr))
      return hr;
    hr = interop->GetForWindow(hwnd_, IID_PPV_ARGS(&controls_));
    if (FAILED(hr))
      return hr;
    hr = controls_->get_DisplayUpdater(&display_);
    if (FAILED(hr))
      return hr;
    controls_.As(&controls2_);

    buttonHandler_ =
        Callback<ButtonHandler>(this, &Controller::OnButtonPressed);
    hr = controls_->add_ButtonPressed(buttonHandler_.Get(), &buttonToken_);
    if (FAILED(hr))
      return hr;
    buttonRegistered_ = true;
    if (controls2_) {
      seekHandler_ =
          Callback<SeekHandler>(this, &Controller::OnPositionChangeRequested);
      hr = controls2_->add_PlaybackPositionChangeRequested(seekHandler_.Get(),
                                                           &seekToken_);
      if (FAILED(hr))
        return hr;
      seekRegistered_ = true;
    }

    if (FAILED(hr = controls_->put_IsEnabled(FALSE)) ||
        FAILED(hr = controls_->put_IsPlayEnabled(FALSE)) ||
        FAILED(hr = controls_->put_IsPauseEnabled(FALSE)) ||
        FAILED(hr = controls_->put_IsNextEnabled(FALSE)) ||
        FAILED(hr = controls_->put_IsPreviousEnabled(FALSE)) ||
        FAILED(hr = controls_->put_IsStopEnabled(FALSE)) ||
        FAILED(hr = controls_->put_IsFastForwardEnabled(FALSE)) ||
        FAILED(hr = controls_->put_IsRewindEnabled(FALSE))) {
      return hr;
    }
    return S_OK;
  }

  void CleanupControls() {
    if (controls_ && buttonRegistered_)
      controls_->remove_ButtonPressed(buttonToken_);
    if (controls2_ && seekRegistered_)
      controls2_->remove_PlaybackPositionChangeRequested(seekToken_);
    if (controls_)
      controls_->put_IsEnabled(FALSE);
    if (display_) {
      display_->ClearAll();
      display_->Update();
    }
    buttonRegistered_ = false;
    seekRegistered_ = false;
    buttonHandler_.Reset();
    seekHandler_.Reset();
    display_.Reset();
    controls2_.Reset();
    controls_.Reset();
  }

  HRESULT
  OnButtonPressed(ISystemMediaTransportControls *,
                  ISystemMediaTransportControlsButtonPressedEventArgs *args) {
    ButtonCallback callback;
    {
      std::lock_guard lock(mutex_);
      callback = stopRequested_ ? nullptr : buttonCallback_;
    }
    if (!args || !callback)
      return S_OK;
    SystemMediaTransportControlsButton button;
    HRESULT hr = args->get_Button(&button);
    if (FAILED(hr))
      return hr;
    callback(static_cast<int>(button));
    return S_OK;
  }

  HRESULT
  OnPositionChangeRequested(ISystemMediaTransportControls *,
                            IPlaybackPositionChangeRequestedEventArgs *args) {
    SeekCallback callback;
    {
      std::lock_guard lock(mutex_);
      callback = stopRequested_ ? nullptr : seekCallback_;
    }
    if (!args || !callback)
      return S_OK;
    TimeSpan requested{};
    HRESULT hr = args->get_RequestedPlaybackPosition(&requested);
    if (FAILED(hr))
      return hr;
    callback(std::max(0LL, requested.Duration / 10000));
    return S_OK;
  }

  void ApplyUpdate(const PendingUpdate &update) {
    if (!display_ || !controls_)
      return;

    const BOOL controlsEnabled = update.controlsEnabled ? TRUE : FALSE;
    controls_->put_IsEnabled(update.title.empty() ? FALSE : TRUE);
    controls_->put_IsPlayEnabled(controlsEnabled);
    controls_->put_IsPauseEnabled(controlsEnabled);
    controls_->put_IsNextEnabled(controlsEnabled);
    controls_->put_IsPreviousEnabled(controlsEnabled);
    controls_->put_IsStopEnabled(controlsEnabled);
    controls_->put_IsFastForwardEnabled(controlsEnabled);
    controls_->put_IsRewindEnabled(controlsEnabled);

    HStringReference title(update.title.c_str());
    HStringReference artist(update.artist.c_str());
    HStringReference album(update.album.c_str());

    if (update.title.empty()) {
      display_->ClearAll();
      display_->Update();
    } else {
      display_->put_Type(MediaPlaybackType_Music);
      ComPtr<IMusicDisplayProperties> music;
      if (SUCCEEDED(display_->get_MusicProperties(&music))) {
        music->put_Title(title.Get());
        music->put_Artist(artist.Get());
        ComPtr<IMusicDisplayProperties2> music2;
        if (SUCCEEDED(music.As(&music2))) {
          music2->put_AlbumTitle(album.Get());
        }
      }
      display_->Update();
    }

    if (controls2_) {
      HStringReference className(
          L"Windows.Media.SystemMediaTransportControlsTimelineProperties");
      ComPtr<IInspectable> instance;
      ComPtr<ISystemMediaTransportControlsTimelineProperties> timeline;
      if (SUCCEEDED(RoActivateInstance(className.Get(), &instance)) &&
          SUCCEEDED(instance.As(&timeline))) {
        const long long durationMs = std::max(0LL, update.durationMs);
        const long long positionMs =
            durationMs > 0 ? std::clamp(update.positionMs, 0LL, durationMs) : 0;
        timeline->put_StartTime(TimeSpan{0});
        timeline->put_EndTime(TimeSpan{durationMs * 10000});
        timeline->put_MinSeekTime(TimeSpan{0});
        timeline->put_MaxSeekTime(TimeSpan{durationMs * 10000});
        timeline->put_Position(TimeSpan{positionMs * 10000});
        controls2_->UpdateTimelineProperties(timeline.Get());
      }
    }

    MediaPlaybackStatus status = MediaPlaybackStatus_Stopped;
    if (update.status == 1)
      status = MediaPlaybackStatus_Playing;
    if (update.status == 2)
      status = MediaPlaybackStatus_Paused;
    controls_->put_PlaybackStatus(status);
  }

  std::mutex mutex_;
  std::condition_variable readyCondition_;
  std::condition_variable updateCondition_;
  std::thread thread_;
  std::optional<PendingUpdate> pendingUpdate_;
  HWND hwnd_ = nullptr;
  ButtonCallback buttonCallback_ = nullptr;
  SeekCallback seekCallback_ = nullptr;
  EventRegistrationToken buttonToken_{};
  EventRegistrationToken seekToken_{};
  ComPtr<ButtonHandler> buttonHandler_;
  ComPtr<SeekHandler> seekHandler_;
  bool buttonRegistered_ = false;
  bool seekRegistered_ = false;
  ComPtr<ISystemMediaTransportControls> controls_;
  ComPtr<ISystemMediaTransportControls2> controls2_;
  ComPtr<ISystemMediaTransportControlsDisplayUpdater> display_;
  bool ready_ = false;
  bool initialized_ = false;
  bool stopRequested_ = false;
};

Controller controller;

} // namespace

extern "C" __declspec(dllexport) int __cdecl
metrolist_smtc_start(void *hwnd, ButtonCallback buttonCallback,
                     SeekCallback seekCallback) {
  return controller.Start(static_cast<HWND>(hwnd), buttonCallback,
                          seekCallback);
}

extern "C" __declspec(dllexport) void __cdecl metrolist_smtc_stop() {
  controller.Stop();
}

extern "C" __declspec(dllexport) void __cdecl
metrolist_smtc_update(const wchar_t *title, const wchar_t *artist,
                      const wchar_t *album, long long positionMs,
                      long long durationMs, int status, int controlsEnabled) {
  controller.SetUpdate(title, artist, album, positionMs, durationMs, status,
                       controlsEnabled);
}
