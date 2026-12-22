using Microsoft.Win32;
using System.Net.Http;
using System.Windows;

namespace FlashShare.Windows;

public partial class MainWindow : Window
{
    private PairingServer? _pairingServer;
    private QrPairWindow? _qrWindow;

    public MainWindow()
    {
        InitializeComponent();
        Loaded += async (_, _) => await CheckForUpdateAsync();
    }

    private void Refresh_Click(object sender, RoutedEventArgs e) =>
        StatusText.Text = "Searching for nearby FLASH SHARE devices…";

    private void ChooseFiles_Click(object sender, RoutedEventArgs e)
    {
        var dialog = new OpenFileDialog { Multiselect = true, Title = "Select files to share" };
        if (dialog.ShowDialog() == true)
            StatusText.Text = $"{dialog.FileNames.Length} file(s) selected. Device transfer service is not connected yet.";
    }

    private void ChooseFolder_Click(object sender, RoutedEventArgs e)
    {
        MessageBox.Show("Folder selection and transfer will be enabled with the Windows transfer service.",
            "FLASH SHARE", MessageBoxButton.OK, MessageBoxImage.Information);
    }

    private void Qr_Click(object sender, RoutedEventArgs e)
    {
        try
        {
            if (_qrWindow is not null) { _qrWindow.Activate(); return; }
            _pairingServer = new PairingServer();
            _pairingServer.DevicePaired += () => Dispatcher.Invoke(() =>
            {
                StatusText.Text = "Android device paired successfully.";
                _qrWindow?.Close();
            });
            _qrWindow = new QrPairWindow(_pairingServer.QrPayload) { Owner = this };
            _qrWindow.Closed += (_, _) =>
            {
                _qrWindow = null;
                _pairingServer?.Dispose();
                _pairingServer = null;
            };
            StatusText.Text = $"Waiting for Android to scan the QR code at {_pairingServer.Host}…";
            _qrWindow.Show();
        }
        catch (Exception ex)
        {
            _pairingServer?.Dispose();
            _pairingServer = null;
            MessageBox.Show($"Could not start QR pairing: {ex.Message}", "FLASH SHARE",
                MessageBoxButton.OK, MessageBoxImage.Warning);
        }
    }

    private static async Task CheckForUpdateAsync()
    {
        try
        {
            using var client = new HttpClient();
            client.DefaultRequestHeaders.UserAgent.ParseAdd("FLASH-SHARE-Windows");
            var json = await client.GetStringAsync(
                "https://api.github.com/repos/tareq112103-sketch/FLASH-SHARE/releases/latest");
            using var doc = System.Text.Json.JsonDocument.Parse(json);
            var tag = doc.RootElement.GetProperty("tag_name").GetString()?.TrimStart('v');
            var current = typeof(MainWindow).Assembly.GetName().Version?.ToString(3) ?? "1.0.0";
            if (tag is not null && Version.TryParse(tag, out var latest) &&
                Version.TryParse(current, out var installed) && latest > installed)
            {
                var asset = doc.RootElement.GetProperty("assets").EnumerateArray()
                    .FirstOrDefault(a => a.GetProperty("name").GetString()?.EndsWith(".msi", StringComparison.OrdinalIgnoreCase) == true
                                      || a.GetProperty("name").GetString()?.EndsWith(".exe", StringComparison.OrdinalIgnoreCase) == true);
                if (asset.ValueKind != System.Text.Json.JsonValueKind.Undefined)
                {
                    var url = asset.GetProperty("browser_download_url").GetString();
                    if (MessageBox.Show($"FLASH SHARE {tag} is available. Open the GitHub download page?",
                        "Update available", MessageBoxButton.YesNo, MessageBoxImage.Information) == MessageBoxResult.Yes)
                        System.Diagnostics.Process.Start(new System.Diagnostics.ProcessStartInfo(url!) { UseShellExecute = true });
                }
            }
        }
        catch { /* Update checks must never prevent app startup. */ }
    }
}
