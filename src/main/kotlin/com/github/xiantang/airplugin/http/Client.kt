package com.github.xiantang.airplugin.http

import com.google.gson.JsonParser
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI

internal class Client(private val endpoint: URI = URI("http://localhost:6788")) {
    fun getAirStatus() = request("GET")
    fun postAirStatus() = request("POST")

    private fun request(method: String): AirState {
        val connection = endpoint.toURL().openConnection() as HttpURLConnection
        try {
            connection.requestMethod = method
            connection.connectTimeout = 2000
            connection.readTimeout = 2000
            connection.instanceFollowRedirects = false
            if (connection.responseCode != 200) throw IOException("HTTP ${connection.responseCode}")
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            return try {
                val json = JsonParser.parseString(body).asJsonObject
                val state = requireNotNull(json["state"]).asString
                val pid = json["pid"]?.asInt ?: -1
                require(state != "running" || pid > 0)
                AirState(state, pid)
            } catch (e: RuntimeException) {
                throw IOException("Invalid Air status", e)
            }
        } finally {
            connection.disconnect()
        }
    }
}
