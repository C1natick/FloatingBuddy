package com.example.buddy

import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

object ClaudeClient {

    private const val MODEL = "claude-sonnet-5-5"
    private const val SYSTEM =
        "Ты милый маленький помощник-персонаж на экране телефона. " +
        "Отвечай коротко и по делу (1-4 предложения), на языке пользователя."

    /** messages: массив {"role":"user"|"assistant","content":"..."} */
    fun ask(apiKey: String, messages: JSONArray): String {
        val conn = URL("https://api.anthropic.com/v1/messages").openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.connectTimeout = 15000
            conn.readTimeout = 60000
            conn.doOutput = true
            conn.setRequestProperty("content-type", "application/json")
            conn.setRequestProperty("x-api-key", apiKey)
            conn.setRequestProperty("anthropic-version", "2023-06-01")

            val body = JSONObject()
                .put("model", MODEL)
                .put("max_tokens", 600)
                .put("system", SYSTEM)
                .put("messages", messages)

            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() } ?: ""

            if (code !in 200..299) {
                val msg = try {
                    JSONObject(text).getJSONObject("error").getString("message")
                } catch (e: Exception) { text.take(200) }
                throw IOException("Ошибка $code: $msg")
            }

            val content = JSONObject(text).getJSONArray("content")
            val sb = StringBuilder()
            for (i in 0 until content.length()) {
                val block = content.getJSONObject(i)
                if (block.optString("type") == "text") sb.append(block.getString("text"))
            }
            return sb.toString().trim().ifEmpty { "(пустой ответ)" }
        } finally {
            conn.disconnect()
        }
    }
}
