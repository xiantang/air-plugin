package com.github.xiantang.airplugin.http

import com.sun.net.httpserver.HttpServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.IOException
import java.net.InetSocketAddress
import java.net.URI

class ClientTest {
    private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    private val client = Client(URI("http://127.0.0.1:${server.address.port}"))

    @After
    fun stop() = server.stop(0)

    private fun start(code: Int = 200, response: (String) -> String) {
        server.createContext("/") { exchange ->
            val body = response(exchange.requestMethod).toByteArray()
            exchange.sendResponseHeaders(code, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        server.start()
    }

    @Test
    fun readsAndAcknowledgesStatus() {
        start { method ->
            when (method) {
                "GET" -> """{"state":"running","pid":123}"""
                "POST" -> """{"state":"dead"}"""
                else -> "{}"
            }
        }
        assertEquals(AirState("running", 123), client.getAirStatus())
        assertEquals(AirState("dead", -1), client.postAirStatus())
    }

    @Test
    fun rejectsRunningWithoutValidParent() {
        start { """{"state":"running","pid":-1}""" }
        assertThrows(IOException::class.java) { client.getAirStatus() }
    }

    @Test
    fun rejectsErrorResponse() {
        start(503) { """{"state":"running","pid":123}""" }
        assertThrows(IOException::class.java) { client.getAirStatus() }
    }
}
