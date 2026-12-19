package com.passerelle

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object Api {
    fun request(base: String, path: String, key: String, method: String = "GET", body: JSONObject? = null): JSONObject? {
        var c: HttpURLConnection? = null
        return try {
            c = URL(base.trimEnd('/') + path).openConnection() as HttpURLConnection
            c.requestMethod = method
            c.connectTimeout = 8000
            c.readTimeout = 15000
            c.setRequestProperty("x-gateway-key", key)
            if (body != null) {
                c.doOutput = true
                c.setRequestProperty("Content-Type", "application/json")
                c.outputStream.use { it.write(body.toString().toByteArray()) }
            }
            val stream = if (c.responseCode in 200..299) c.inputStream else c.errorStream
            JSONObject(stream.bufferedReader().readText())
        } catch (e: Exception) {
            null
        } finally {
            c?.disconnect()
        }
    }
}
