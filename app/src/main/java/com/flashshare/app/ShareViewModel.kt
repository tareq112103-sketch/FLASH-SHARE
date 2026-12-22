package com.flashshare.app

import android.app.Application
import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.concurrent.atomic.AtomicBoolean

data class Peer(val name: String, val host: String, val port: Int)
data class HistoryItem(val name: String, val detail: String)

class ShareViewModel(app: Application) : AndroidViewModel(app) {
    private val _peers = MutableStateFlow<List<Peer>>(emptyList())
    val peers: StateFlow<List<Peer>> = _peers
    private val _history = MutableStateFlow<List<HistoryItem>>(emptyList())
    val history: StateFlow<List<HistoryItem>> = _history
    private val _status = MutableStateFlow("Ready to discover devices.")
    val status: StateFlow<String> = _status

    private val nsd = app.getSystemService(Context.NSD_SERVICE) as NsdManager
    private var discovery: NsdManager.DiscoveryListener? = null
    private val discovering = AtomicBoolean(false)

    init { startDiscovery() }

    fun startDiscovery() {
        if (!discovering.compareAndSet(false, true)) {
            _status.value = "Searching for FLASH SHARE devices…"
            return
        }
        _peers.value = emptyList()
        _status.value = "Searching for FLASH SHARE devices…"
        val listener = object : NsdManager.DiscoveryListener {
            override fun onStartDiscoveryFailed(serviceType: String?, errorCode: Int) {
                discovering.set(false)
                _status.value = "Discovery unavailable. Check Wi-Fi and local network access."
            }
            override fun onStopDiscoveryFailed(serviceType: String?, errorCode: Int) {
                discovering.set(false)
            }
            override fun onDiscoveryStarted(serviceType: String?) {}
            override fun onDiscoveryStopped(serviceType: String?) { discovering.set(false) }
            override fun onServiceFound(service: NsdServiceInfo) {
                if (service.serviceType?.contains("_flashshare._tcp") == true) {
                    nsd.resolveService(service, object : NsdManager.ResolveListener {
                        override fun onResolveFailed(info: NsdServiceInfo?, errorCode: Int) {}
                        override fun onServiceResolved(info: NsdServiceInfo) {
                            val address = info.host?.hostAddress ?: return
                            val peer = Peer(info.serviceName ?: "FLASH SHARE device", address, info.port)
                            _peers.value = (_peers.value.filterNot { it.host == address } + peer)
                            _status.value = "${_peers.value.size} device(s) found."
                        }
                    })
                }
            }
            override fun onServiceLost(service: NsdServiceInfo) {
                _peers.value = _peers.value.filterNot { it.name == service.serviceName }
            }
        }
        discovery = listener
        try { nsd.discoverServices("_flashshare._tcp.", NsdManager.PROTOCOL_DNS_SD, listener) }
        catch (_: Exception) {
            discovering.set(false)
            _status.value = "Could not start discovery on this network."
        }
    }

    fun pickFiles(uris: List<Uri>) {
        if (uris.isEmpty()) return
        _history.value = listOf(HistoryItem("${uris.size} selected file(s)", "Ready to send • selection received")) + _history.value
        _status.value = "${uris.size} file(s) selected. Choose a discovered device to send."
    }

    fun sendTo(peer: Peer) {
        _status.value = "Selected ${peer.name}. File transfer transport is being wired up."
    }

    override fun onCleared() {
        discovery?.let { try { nsd.stopServiceDiscovery(it) } catch (_: Exception) {} }
        super.onCleared()
    }
}
