using System;
using System.Collections.Generic;
using System.IO;
using System.Linq;
using System.Text.Json;
using System.Threading.Tasks;
using System.Windows.Forms;
using Microsoft.Web.WebView2.Core;
using Microsoft.Web.WebView2.WinForms;

namespace MetroWv2Helper
{
    static class Program
    {
        private static string? _outputPath;
        private static string _provider = "youtube";
        private static string? _loginUrl;

        [STAThread]
        static void Main(string[] args)
        {
            // Parse arguments
            for (int i = 0; i < args.Length; i++)
            {
                if (args[i] == "--output" && i + 1 < args.Length)
                {
                    _outputPath = args[i + 1];
                }
                else if (args[i] == "--login-url" && i + 1 < args.Length)
                {
                    var uri = new Uri(args[i + 1]);
                    if (uri.Scheme != "https" || (uri.Host != "music.youtube.com" && uri.Host != "www.youtube.com" && uri.Host != "accounts.google.com"))
                        throw new ArgumentException("Unsupported login URL");
                    _loginUrl = uri.AbsoluteUri;
                }
                else if (args[i] == "--provider" && i + 1 < args.Length)
                {
                    _provider = args[i + 1].ToLowerInvariant();
                }
            }

            Application.EnableVisualStyles();
            Application.SetCompatibleTextRenderingDefault(false);
            Application.Run(new LoginForm(_outputPath, _provider, _loginUrl));
        }
    }

    public class LoginForm : Form
    {
        private WebView2 _webView;
        private readonly string? _outputPath;
        private string _provider;
        private readonly string? _loginUrl;
        private bool _completed = false;
        private string? _userDataFolder;

        public LoginForm(string? outputPath, string provider, string? loginUrl)
        {
            _outputPath = outputPath;
            _provider = provider;
            _loginUrl = loginUrl;
            Text = provider == "spotify" ? "Metrolist login for Spotify" : "Metrolist login for YouTube Music";
            Size = new System.Drawing.Size(800, 800);
            StartPosition = FormStartPosition.CenterScreen;

            _webView = new WebView2 { Dock = DockStyle.Fill };
            Controls.Add(_webView);

            InitializeAsync();
        }

        private async void InitializeAsync()
        {
            try
            {
                string localAppData = Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData);
                TryDeleteDirectory(Path.Combine(localAppData, "Metrolist", "spotify-login-helper"));
                TryDeleteDirectory(Path.Combine(localAppData, "Metrolist", "login-helper"));
                _userDataFolder = Path.Combine(Path.GetTempPath(), "Metrolist-login-" + Guid.NewGuid().ToString("N"));

                var env = await CoreWebView2Environment.CreateAsync(null, _userDataFolder);
                var controllerOptions = env.CreateCoreWebView2ControllerOptions();
                controllerOptions.IsInPrivateModeEnabled = true;
                await _webView.EnsureCoreWebView2Async(env, controllerOptions);

                _webView.CoreWebView2.SourceChanged += OnSourceChanged;
                string loginUrl = _provider == "spotify"
                    ? "https://accounts.spotify.com/login?continue=https%3A%2F%2Fopen.spotify.com%2F"
                    : _loginUrl ?? "https://accounts.google.com/ServiceLogin?continue=https://music.youtube.com";
                _webView.CoreWebView2.Navigate(loginUrl);
            }
            catch (Exception ex)
            {
                Console.Error.WriteLine("Login initialization failed: " + ex.Message);
                Close();
            }
        }

        protected override void OnFormClosed(FormClosedEventArgs e)
        {
            _webView.Dispose();
            if (_userDataFolder != null) TryDeleteDirectory(_userDataFolder);
            base.OnFormClosed(e);
        }

        private static void TryDeleteDirectory(string path)
        {
            for (int attempt = 0; attempt < 5 && Directory.Exists(path); attempt++)
            {
                try
                {
                    Directory.Delete(path, true);
                }
                catch
                {
                    System.Threading.Thread.Sleep(200);
                }
            }
        }

        private async void OnSourceChanged(object? sender, CoreWebView2SourceChangedEventArgs e)
        {
            if (_completed) return;

            string url = _webView.CoreWebView2.Source;
            if (_provider == "spotify" && url.StartsWith("https://open.spotify.com"))
            {
                await TryExtractSpotifyAsync();
            }
            else if (_provider != "spotify" && url.Contains("music.youtube.com"))
            {
                await TryExtractAsync();
            }
        }

        private async Task TryExtractSpotifyAsync()
        {
            try
            {
                var cookies = await _webView.CoreWebView2.CookieManager.GetCookiesAsync("https://open.spotify.com");
                var sessionCookie = cookies.FirstOrDefault(cookie => cookie.Name == "sp_dc")?.Value;
                if (string.IsNullOrWhiteSpace(sessionCookie)) return;

                var result = new { spotifyCookie = sessionCookie };
                _webView.CoreWebView2.CookieManager.DeleteAllCookies();
                WriteResult(result);
                _completed = true;
                Close();
            }
            catch (Exception ex)
            {
                Console.Error.WriteLine("Spotify extraction failed: " + ex.Message);
            }
        }

        private async Task TryExtractAsync()
        {
            try
            {
                var cookieManager = _webView.CoreWebView2.CookieManager;

                var musicCookies = await cookieManager.GetCookiesAsync("https://music.youtube.com");
                var youtubeCookies = await cookieManager.GetCookiesAsync("https://www.youtube.com");

                var allCookies = new Dictionary<string, string>();
                foreach (var c in youtubeCookies) allCookies[c.Name] = c.Value;
                foreach (var c in musicCookies) allCookies[c.Name] = c.Value;

                string cookieString = string.Join("; ", allCookies.Select(kv => $"{kv.Key}={kv.Value}"));

                if (!new[] { "SAPISID", "__Secure-3PAPISID", "__Secure-1PAPISID" }
                    .Any(name => allCookies.TryGetValue(name, out var value) && !string.IsNullOrEmpty(value)))
                {
                    return; // Not logged in yet
                }

                // Extract data from JS
                string visitorData = await _webView.CoreWebView2.ExecuteScriptAsync("(window.yt && window.yt.config_ && window.yt.config_.VISITOR_DATA) || (window.ytcfg && window.ytcfg.data_ && window.ytcfg.data_.VISITOR_DATA) || ''");
                string dataSyncId = await _webView.CoreWebView2.ExecuteScriptAsync("(window.yt && window.yt.config_ && window.yt.config_.DATASYNC_ID) || (window.ytcfg && window.ytcfg.data_ && window.ytcfg.data_.DATASYNC_ID) || ''");
                string sessionIndex = await _webView.CoreWebView2.ExecuteScriptAsync("String((window.yt && window.yt.config_ && window.yt.config_.SESSION_INDEX) ?? (window.ytcfg && window.ytcfg.data_ && window.ytcfg.data_.SESSION_INDEX) ?? '0')");

                visitorData = JsonDocument.Parse(visitorData).RootElement.GetString() ?? "";
                dataSyncId = JsonDocument.Parse(dataSyncId).RootElement.GetString()?.Split("||")[0] ?? "";
                sessionIndex = JsonDocument.Parse(sessionIndex).RootElement.GetString() ?? "0";

                var result = new
                {
                    cookie = cookieString,
                    visitorData = visitorData,
                    dataSyncId = dataSyncId,
                    authUser = sessionIndex
                };

                WriteResult(result);
                cookieManager.DeleteAllCookies();

                _completed = true;
                this.Close();
            }
            catch (Exception ex)
            {
                Console.Error.WriteLine("Extraction failed: " + ex.Message);
            }
        }

        private void WriteResult<T>(T result)
        {
            if (_completed) return;
            string json = JsonSerializer.Serialize(result);
            if (_outputPath == null)
            {
                Console.Out.Write(json);
                Console.Out.Flush();
            }
            else
            {
                File.WriteAllText(_outputPath, json);
            }
            _completed = true;
        }
    }
}
