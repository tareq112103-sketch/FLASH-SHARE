# FLASH SHARE for Windows 11

Native Windows desktop companion built with .NET 8 WPF.

## Build

```powershell
dotnet publish windows/FLASH-SHARE.Windows/FLASH-SHARE.Windows.csproj -c Release -r win-x64 --self-contained true -p:PublishSingleFile=true -o publish/windows
```

The Windows GitHub Actions workflow uploads a Windows x64 build artifact.

## Current status

This is the initial desktop UI and GitHub release-check scaffold. Nearby-device discovery, QR pairing, sending/receiving, resumable transfers, folder transfer, and persistent history still require the shared transfer protocol implementation.
