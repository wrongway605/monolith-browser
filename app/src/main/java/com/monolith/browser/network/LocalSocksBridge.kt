package com.monolith.browser.network

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.io.BufferedInputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket

class LocalSocksBridge {
    private var serverSocket: ServerSocket? = null
    private var bridgeJob: Job? = null
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    @Volatile
    var localPort: Int = -1
        private set

    @Volatile
    var activeBridge: String = ""
        private set

    fun start(config: ProfileProxyConfig): Int {
        stop()
        activeBridge = config.torBridge.trim()
        val server = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
        serverSocket = server
        localPort = server.localPort

        bridgeJob = scope.launch {
            while (isActive && !server.isClosed) {
                try {
                    val client = server.accept()
                    launch { handleClient(client, config) }
                } catch (_: Exception) {
                    if (server.isClosed) break
                }
            }
        }
        return localPort
    }

    fun stop() {
        bridgeJob?.cancel()
        runCatching { serverSocket?.close() }
        serverSocket = null
        localPort = -1
        activeBridge = ""
    }

    private fun parseConnectTarget(authority: String): Pair<String, Int>? {
        val trimmed = authority.trim()
        if (trimmed.isEmpty()) return null

        return if (trimmed.startsWith("[")) {
            val closeIdx = trimmed.indexOf(']')
            if (closeIdx <= 1) return null
            val host = trimmed.substring(1, closeIdx)
            val port = if (trimmed.length > closeIdx + 1 && trimmed[closeIdx + 1] == ':') {
                trimmed.substring(closeIdx + 2).toIntOrNull()
            } else {
                443
            }
            if (port != null && port in 1..65535) host to port else null
        } else {
            val colonIdx = trimmed.lastIndexOf(':')
            if (colonIdx > 0) {
                val host = trimmed.substring(0, colonIdx)
                val port = trimmed.substring(colonIdx + 1).toIntOrNull()
                if (host.isNotBlank() && port != null && port in 1..65535) host to port else null
            } else {
                trimmed to 443
            }
        }
    }

    private fun handleClient(client: Socket, config: ProfileProxyConfig) {
        client.use { clientSocket ->
            val clientIn = BufferedInputStream(clientSocket.getInputStream())
            val clientOut = clientSocket.getOutputStream()

            val requestLine = readLine(clientIn) ?: return
            // Ожидаем "CONNECT host:port HTTP/1.1"
            val parts = requestLine.split(" ")
            if (parts.size < 2 || !parts[0].equals("CONNECT", ignoreCase = true)) {
                clientOut.write("HTTP/1.1 405 Method Not Allowed\r\n\r\n".toByteArray())
                return
            }

            // Пропускаем остальные заголовки CONNECT
            while (true) {
                val header = readLine(clientIn) ?: break
                if (header.isEmpty()) break
            }

            val parsedTarget = parseConnectTarget(parts[1])
            if (parsedTarget == null) {
                clientOut.write("HTTP/1.1 400 Bad Request\r\n\r\n".toByteArray())
                return
            }
            val (targetHost, targetPort) = parsedTarget

            val remote = connectViaSocks5(config, targetHost, targetPort)
            if (remote == null) {
                clientOut.write("HTTP/1.1 502 Bad Gateway\r\n\r\n".toByteArray())
                return
            }

            remote.use { remoteSocket ->
                clientOut.write("HTTP/1.1 200 Connection Established\r\n\r\n".toByteArray())
                clientOut.flush()

                val t1 = scope.launch { pipe(clientIn, remoteSocket.getOutputStream()) }
                val t2 = scope.launch { pipe(remoteSocket.getInputStream(), clientOut) }
                runBlocking {
                    t1.join()
                    t2.join()
                }
            }
        }
    }

    private fun connectViaSocks5(
        config: ProfileProxyConfig,
        targetHost: String,
        targetPort: Int
    ): Socket? {
        return try {
            val socket = Socket(config.host, config.port)
            val out = socket.getOutputStream()
            val inp = socket.getInputStream()

            val hasAuth = config.username.isNotEmpty()
            if (hasAuth) {
                out.write(byteArrayOf(0x05, 0x02, 0x00, 0x02))
            } else {
                out.write(byteArrayOf(0x05, 0x01, 0x00))
            }
            out.flush()

            val methodResp = ByteArray(2)
            if (inp.read(methodResp) != 2 || methodResp[0] != 0x05.toByte()) {
                socket.close(); return null
            }

            // Авторизация RFC 1929 (логин/пароль)
            if (methodResp[1] == 0x02.toByte()) {
                val u = config.username.toByteArray(Charsets.UTF_8)
                val p = config.password.toByteArray(Charsets.UTF_8)
                val authBuf = ByteArray(3 + u.size + p.size)
                authBuf[0] = 0x01
                authBuf[1] = u.size.toByte()
                System.arraycopy(u, 0, authBuf, 2, u.size)
                authBuf[2 + u.size] = p.size.toByte()
                System.arraycopy(p, 0, authBuf, 3 + u.size, p.size)
                out.write(authBuf)
                out.flush()

                val authResp = ByteArray(2)
                if (inp.read(authResp) != 2 || authResp[1] != 0x00.toByte()) {
                    socket.close(); return null
                }
            } else if (methodResp[1] != 0x00.toByte()) {
                socket.close(); return null
            }

            // Команда CONNECT (доменное имя, чтобы не было DNS-утечки)
            val hostBytes = targetHost.toByteArray(Charsets.UTF_8)
            val req = ByteArray(7 + hostBytes.size)
            req[0] = 0x05 // VER
            req[1] = 0x01 // CMD = CONNECT
            req[2] = 0x00 // RSV
            req[3] = 0x03 // ATYP = DOMAINNAME
            req[4] = hostBytes.size.toByte()
            System.arraycopy(hostBytes, 0, req, 5, hostBytes.size)
            req[5 + hostBytes.size] = ((targetPort shr 8) and 0xFF).toByte()
            req[6 + hostBytes.size] = (targetPort and 0xFF).toByte()
            out.write(req)
            out.flush()

            val rep = ByteArray(4)
            if (inp.read(rep) != 4 || rep[1] != 0x00.toByte()) {
                socket.close(); return null
            }
            // Пропускаем BND.ADDR + BND.PORT
            when (rep[3].toInt()) {
                0x01 -> inp.readNBytesCompat(6)
                0x03 -> {
                    val len = inp.read()
                    inp.readNBytesCompat(len + 2)
                }
                0x04 -> inp.readNBytesCompat(18)
            }
            socket
        } catch (_: Exception) {
            null
        }
    }

    private fun pipe(input: InputStream, output: OutputStream) {
        val buf = ByteArray(8192)
        try {
            while (true) {
                val read = input.read(buf)
                if (read == -1) break
                output.write(buf, 0, read)
                output.flush()
            }
        } catch (_: Exception) {
        }
    }

    private fun readLine(input: InputStream): String? {
        val sb = StringBuilder()
        while (true) {
            val b = input.read()
            if (b == -1) return if (sb.isEmpty()) null else sb.toString()
            if (b == '\n'.code) break
            if (b != '\r'.code) sb.append(b.toChar())
        }
        return sb.toString()
    }

    private fun InputStream.readNBytesCompat(n: Int) {
        var remaining = n
        while (remaining > 0) {
            val skipped = read(ByteArray(remaining))
            if (skipped <= 0) break
            remaining -= skipped
        }
    }
}
