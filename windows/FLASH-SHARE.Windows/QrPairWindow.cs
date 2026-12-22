using QRCoder;
using System.IO;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Media;
using System.Windows.Media.Imaging;

namespace FlashShare.Windows;

public sealed class QrPairWindow : Window
{
    public QrPairWindow(string payload)
    {
        Title = "Connect Android device";
        Width = 420;
        Height = 520;
        WindowStartupLocation = WindowStartupLocation.CenterOwner;
        Background = Brushes.White;
        var panel = new StackPanel { Margin = new Thickness(24), HorizontalAlignment = HorizontalAlignment.Center };
        panel.Children.Add(new TextBlock {
            Text = "Scan this QR code with FLASH SHARE on Android",
            FontSize = 17, FontWeight = FontWeights.SemiBold,
            TextWrapping = TextWrapping.Wrap, TextAlignment = TextAlignment.Center,
            Margin = new Thickness(0, 0, 0, 16), Foreground = new SolidColorBrush(Color.FromRgb(23,37,84))
        });
        using var generator = new QRCodeGenerator();
        using var data = generator.CreateQrCode(payload, QRCodeGenerator.ECCLevel.Q);
        var qr = new PngByteQRCode(data);
        var bitmap = BitmapFromBytes(qr.GetGraphic(8));
        panel.Children.Add(new Image { Source = bitmap, Width = 270, Height = 270, Stretch = Stretch.Uniform });
        panel.Children.Add(new TextBlock {
            Text = "Keep both devices on the same Wi-Fi network. This pairing code is temporary.",
            TextWrapping = TextWrapping.Wrap, TextAlignment = TextAlignment.Center,
            Margin = new Thickness(0, 16, 0, 0), Foreground = Brushes.DimGray
        });
        Content = panel;
    }

    private static BitmapImage BitmapFromBytes(byte[] bytes)
    {
        using var stream = new MemoryStream(bytes);
        var image = new BitmapImage();
        image.BeginInit();
        image.CacheOption = BitmapCacheOption.OnLoad;
        image.StreamSource = stream;
        image.EndInit();
        image.Freeze();
        return image;
    }
}
