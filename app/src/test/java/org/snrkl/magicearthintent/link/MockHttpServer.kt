package org.snrkl.magicearthintent.link

import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.Collections
import kotlin.concurrent.thread

/**
 * Minimal HTTP/1.1 mock server on a raw ServerSocket. The JDK's com.sun.net.httpserver is not on
 * the Android unit-test compile classpath, and this keeps the test classpath free of OkHttp.
 * Each handler returns a status code and response headers; bodies are always empty.
 */
class MockHttpServer : AutoCloseable {

    /** What the server saw for one request. */
    data class Seen(val path: String, val headers: Map<String, String>)

    private val socket = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
    private val routes = Collections.synchronizedMap(mutableMapOf<String, (Seen) -> Pair<Int, Map<String, String>>>())
    val requests: MutableList<Seen> = Collections.synchronizedList(mutableListOf())

    val base: String = "http://127.0.0.1:${socket.localPort}"

    init {
        thread(isDaemon = true) {
            while (!socket.isClosed) {
                val client = runCatching { socket.accept() }.getOrNull() ?: break
                thread(isDaemon = true) { serve(client) }
            }
        }
    }

    fun route(path: String, handler: (Seen) -> Pair<Int, Map<String, String>>) {
        routes[path] = handler
    }

    private fun serve(client: Socket): Unit = client.use {
        val reader = BufferedReader(InputStreamReader(client.getInputStream(), Charsets.ISO_8859_1))
        val requestLine = reader.readLine() ?: return@use
        val path = requestLine.split(' ').getOrElse(1) { "/" }.substringBefore('?')
        val headers = mutableMapOf<String, String>()
        while (true) {
            val line = reader.readLine() ?: break
            if (line.isEmpty()) break
            headers[line.substringBefore(':').trim().lowercase()] = line.substringAfter(':').trim()
        }
        val seen = Seen(path, headers)
        requests += seen
        val (code, responseHeaders) = routes[path]?.invoke(seen) ?: (404 to emptyMap())
        val out = StringBuilder("HTTP/1.1 $code X\r\n")
        responseHeaders.forEach { (k, v) -> out.append("$k: $v\r\n") }
        out.append("Content-Length: 0\r\nConnection: close\r\n\r\n")
        val stream = client.getOutputStream()
        stream.write(out.toString().toByteArray(Charsets.ISO_8859_1))
        stream.flush()
    }

    override fun close() = socket.close()
}
