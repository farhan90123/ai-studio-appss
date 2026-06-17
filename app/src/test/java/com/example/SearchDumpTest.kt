package com.example

import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.Test
import java.io.File

class SearchDumpTest {
    @Test
    fun dumpHtml() {
        val query = "Current weather in Chittagong"
        val client = OkHttpClient()
        val requestBody = FormBody.Builder().add("q", query).build()
        val request = Request.Builder()
            .url("https://lite.duckduckgo.com/lite/")
            .post(requestBody)
            .addHeader("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
            .build()
        
        val response = client.newCall(request).execute()
        val html = response.body?.string() ?: ""
        println("HTML LENGTH: ${html.length}")
        println(html)
    }
}
