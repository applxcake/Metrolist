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
        private static string _outputPath = "auth.json";
        private static string _provider = "youtube";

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
                else if (args[i] == "--provider" && i + 1 < args.Length)
                {
                    _provider = args[i + 1].ToLowerInvariant();
                }
            }

            Application.EnableVisualStyles();
            Application.SetCompatibleTextRenderingDefault(false);
            Application.Run(new LoginForm(_outputPath, _provider));
        }
    }

    public class LoginForm : Form
    {
        private WebView2 _webView;
        private string _outputPath;
        private string _provider;
        private bool _completed = false;

        public LoginForm(string outputPath, string provider)
        {
            _outputPath = outputPath;
            _provider = provider;
            Text = provider == "spotify" ? "Metrolist Login - Spotify" : "Metrolist Login - YouTube Music";
            Size = new System.Drawing.Size(800, 800);
            StartPosition = FormStartPosition.CenterScreen;

            _webView = new WebView2 { Dock = DockStyle.Fill };
            Controls.Add(_webView);

            InitializeAsync();
        }

        private async void InitializeAsync()
        {
            string localAppData = Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData);
            string profileName = _provider == "spotify" ? "spotify-login-helper" : "login-helper";
            string userDataFolder = Path.Combine(localAppData, "Metrolist", profileName);

            var env = await CoreWebView2Environment.CreateAsync(null, userDataFolder);
            await _webView.EnsureCoreWebView2Async(env);

            _webView.CoreWebView2.SourceChanged += OnSourceChanged;
            string loginUrl = _provider == "spotify"
                ? "https://accounts.spotify.com/en/login?continue=https%3A%2F%2Fopen.spotify.com%2F"
                : "https://accounts.google.com/ServiceLogin?continue=https://music.youtube.com";
            _webView.CoreWebView2.Navigate(loginUrl);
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
                File.WriteAllText(_outputPath, JsonSerializer.Serialize(result, new JsonSerializerOptions { WriteIndented = true }));
                _completed = true;
                Close();
            }
            catch (Exception ex)
            {
                Console.WriteLine("Spotify extraction failed: " + ex.Message);
            }
        }

        private async Task TryExtractAsync()
        {
            try
            {
                var cookieManager = _webView.CoreWebView2.CookieManager;

                // Collect cookies from multiple domains to ensure we get SAPISID and others
                var musicCookies = await cookieManager.GetCookiesAsync("https://music.youtube.com");
                var youtubeCookies = await cookieManager.GetCookiesAsync("https://www.youtube.com");
                var googleCookies = await cookieManager.GetCookiesAsync("https://accounts.google.com");

                var allCookies = new Dictionary<string, string>();
                foreach (var c in googleCookies) allCookies[c.Name] = c.Value;
                foreach (var c in youtubeCookies) allCookies[c.Name] = c.Value;
                foreach (var c in musicCookies) allCookies[c.Name] = c.Value;

                string cookieString = string.Join("; ", allCookies.Select(kv => $"{kv.Key}={kv.Value}"));

                if (!allCookies.ContainsKey("SAPISID") && !allCookies.ContainsKey("__Secure-3PAPISID"))
                {
                    return; // Not logged in yet
                }

                // Extract data from JS
                string visitorData = await _webView.CoreWebView2.ExecuteScriptAsync("(window.yt && window.yt.config_ && window.yt.config_.VISITOR_DATA) || (window.ytcfg && window.ytcfg.data_ && window.ytcfg.data_.VISITOR_DATA) || ''");
                string dataSyncId = await _webView.CoreWebView2.ExecuteScriptAsync("(window.yt && window.yt.config_ && window.yt.config_.DATASYNC_ID) || (window.ytcfg && window.ytcfg.data_ && window.ytcfg.data_.DATASYNC_ID) || ''");
                string sessionIndex = await _webView.CoreWebView2.ExecuteScriptAsync("(window.yt && window.yt.config_ && window.yt.config_.SESSION_INDEX) || (window.ytcfg && window.ytcfg.data_ && window.ytcfg.data_.SESSION_INDEX) || '0'");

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

                File.WriteAllText(_outputPath, JsonSerializer.Serialize(result, new JsonSerializerOptions { WriteIndented = true }));

                _completed = true;
                this.Close();
            }
            catch (Exception ex)
            {
                Console.WriteLine("Extraction failed: " + ex.Message);
            }
        }
    }
}
