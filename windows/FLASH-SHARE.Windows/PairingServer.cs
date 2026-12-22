using System.IO;
using System.Linq;
using System.Net;
using System.Net.Sockets;
using System.Security.Cryptography;
using System.Text;

namespace FlashShare.Windows;

public sealed class PairingServer : IDisposable
{
    private readonly TcpListener _listener;
    private readonly string _token;
    private readonly CancellationTokenSource _stop = new();
    private readonly long _expiresAt = DateTimeOffset.UtcNow.AddMinutes(2).ToUnixTimeSeconds();
    private int _hasPaired;
    private readonly Task _loop;

    public int Port { get; }
    public string Host { get; }
    public event Action? DevicePaired;

    public PairingServer()
    {
        Port = 43821;
        Host = GetLanAddress();
        _token = Convert.ToHexString(RandomNumberGenerator.GetBytes(16)).ToLowerInvariant();
        _listener = new TcpListener(IPAddress.Any, Port);
        _listener.Start();
        _loop = Task.Run(ListenAsync);
    }

    public string QrPayload => $"flashshare://pair?host={Host}&port={Port}&token={_token}&expires={_expiresAt}";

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
                var query = parts.Length > 1 ? parts[1].Split(new[] { '?' }, 2, StringSplitOptions.None).ElementAtOrDefault(1) ?? "" : "";
                var parameters = query.Split('&').Select(p => p.Split(new[] { '=' }, 2, StringSplitOptions.None))
                    .Where(p => p.Length == 2)
                    .ToDictionary(p => p[0], p => Uri.UnescapeDataString(p[1]));
                parameters.TryGetValue("token", out var supplied);
                var validExpiry = parameters.TryGetValue("expires", out var expiryText) &&
                    long.TryParse(expiryText, out var expiry) && expiry == _expiresAt &&
                    DateTimeOffset.UtcNow.ToUnixTimeSeconds() <= expiry;
                var tokenMatches = supplied is not null &&
                    CryptographicOperations.FixedTimeEquals(Encoding.UTF8.GetBytes(supplied), Encoding.UTF8.GetBytes(_token));
                var validRequest = parts.Length >= 2 && parts[0] == "POST" &&
                    parts[1].StartsWith("/pair?", StringComparison.Ordinal) && validExpiry && tokenMatches;
                var valid = validRequest && Interlocked.CompareExchange(ref _hasPaired, 1, 0) == 0;
                if (valid) DevicePaired?.Invoke();
                var body = valid ? "Paired with FLASH SHARE Windows device." : "Pairing rejected.";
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
