using System.Net;
using System.Net.Sockets;
using System.Security.Cryptography;
using System.Text;

namespace FlashShare.Windows;

public sealed class PairingServer : IDisposable
{
    private readonly TcpListener _listener;
    private readonly string _token;
    private readonly CancellationTokenSource _stop = new();\n    private readonly long _expiresAt = DateTimeOffset.UtcNow.AddMinutes(2).ToUnixTimeSeconds();\n    private int _hasPaired;
    private readonly Task _loop;

    public int Port { get; }
    public string Host { get; }

    public PairingServer()
    {
        Port = 43821;
        Host = GetLanAddress();
        _token = Convert.ToHexString(RandomNumberGenerator.GetBytes(16)).ToLowerInvariant();
        _listener = new TcpListener(IPAddress.Any, Port);
        _listener.Start();
        _loop = Task.Run(ListenAsync);
    }

    public event Action? DevicePaired;\n\n    public string QrPayload => $"flashshare://pair?host={Host}&port={Port}&token={_token}&expires={_expiresAt}";

    private async Task ListenAsync()
    {
        while (!_stop.IsCancellationRequested)
        {
            try
            {
                using var client = await _listener.AcceptTcpClientAsync(_stop.Token);
                _ = Task.Run(() => HandleClientAsync(client));
            }
            catch (OperationCanceledException) { break; }
            catch (ObjectDisposedException) { break; }
            catch { /* Keep the listener alive after malformed local requests. */ }
        }
    }

    private async Task HandleClientAsync(TcpClient client)
    {
        using (client)
        {
            try
            {
                client.ReceiveTimeout = 5000;
                client.SendTimeout = 5000;
                using var stream = client.GetStream();
                using var reader = new StreamReader(stream, Encoding.ASCII, false, 1024, leaveOpen: true);
                var request = await reader.ReadLineAsync();
                if (request is null) return;
                string? line;
                do { line = await reader.ReadLineAsync(); } while (!string.IsNullOrEmpty(line));
                var parts = request.Split(' ', StringSplitOptions.RemoveEmptyEntries);
                var supplied = parts.Length > 1
                    ? Uri.UnescapeDataString(parts[1].Split("token=", StringSplitOptions.None).LastOrDefault() ?? "")
                    : "";
                var valid = parts.Length >= 2 && parts[0] == "POST" &&
                    parts[1].StartsWith("/pair?token=", StringComparison.Ordinal) &&
                    CryptographicOperations.FixedTimeEquals(Encoding.UTF8.GetBytes(supplied), Encoding.UTF8.GetBytes(_token));
                if (valid) DevicePaired?.Invoke();\n                var body = valid ? "Paired with FLASH SHARE Windows device." : "Pairing rejected.";
                var bytes = Encoding.UTF8.GetBytes(body);
                var status = valid ? "200 OK" : "403 Forbidden";
                var header = Encoding.ASCII.GetBytes($"HTTP/1.1 {status}\r\nContent-Type: text/plain\r\nContent-Length: {bytes.Length}\r\nConnection: close\r\n\r\n");
                await stream.WriteAsync(header);
                await stream.WriteAsync(bytes);
            }
            catch { }
        }
    }

    private static string GetLanAddress()
    {
        using var socket = new Socket(AddressFamily.InterNetwork, SocketType.Dgram, ProtocolType.Udp);
        socket.Connect("8.8.8.8", 65530);
        return ((IPEndPoint)socket.LocalEndPoint!).Address.ToString();
    }

    public void Dispose()
    {
        _stop.Cancel();
        _listener.Stop();
        try { _loop.Wait(1000); } catch { }
        _stop.Dispose();
    }
}
