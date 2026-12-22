package com.flashshare.app

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

object PairingClient {
    suspend fun pair(payload: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val uri = Uri.parse(payload)
            require(uri.scheme == "flashshare" && uri.host == "pair") { "This is not a FLASH SHARE pairing code." }
            val host = uri.getQueryParameter("host") ?: error("QR code has no device address.")
            val port = uri.getQueryParameter("port")?.toIntOrNull() ?: error("QR code has no port.")
            val token = uri.getQueryParameter("token") ?: error("QR code has no pairing token.")
            require(port in 1..65535)
            val connection = URL("http://$host:$port/pair?token=$token").openConnection() as HttpURLConnection
            try {
                connection.requestMethod = "POST"
                connection.connectTimeout = 7000
                connection.readTimeout = 7000
                connection.doOutput = true
                connection.setRequestProperty("Content-Length", "0")
                connection.outputStream.use { }
                val code = connection.responseCode
                val response = (if (code in 200..299) connection.inputStream else connection.errorStream)
                    ?.bufferedReader()?.use { it.readText() }.orEmpty()
                check(code in 200..299) { response.ifBlank { "Pairing was rejected by the Windows device." } }
                response.ifBlank { "Paired successfully with $host." }
            } finally {
                connection.disconnect()
            }
        }
    }
}
