package com.example.domain

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import java.util.concurrent.TimeUnit
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.RequestBody.Companion.toRequestBody

object SearchExecutor {
    private const val TAG = "JarvisSearchExecutor"

    val lastSearchEngineUsed = kotlinx.coroutines.flow.MutableStateFlow("Legacy DDG Search")
    val lastTavilyFallbackOccurred = kotlinx.coroutines.flow.MutableStateFlow<Boolean?>(null)

    val lastSearchProviderSelected = kotlinx.coroutines.flow.MutableStateFlow("LEGACY")
    val lastTavilyRequestStatus = kotlinx.coroutines.flow.MutableStateFlow("NONE")
    val lastTavilyHttpCode = kotlinx.coroutines.flow.MutableStateFlow<Int?>(null)
    val lastAnswerSource = kotlinx.coroutines.flow.MutableStateFlow("LEGACY ORIGINAL")
    val lastFallbackTriggered = kotlinx.coroutines.flow.MutableStateFlow("NO")

    data class SearchResult(
        val title: String,
        val snippet: String,
        val url: String
    )

    suspend fun performWebSearch(
        query: String,
        searchProvider: com.example.domain.SearchProvider = com.example.domain.SearchProvider.LEGACY,
        tavilyKeys: List<com.example.domain.ApiKey> = emptyList()
    ): String {
        return withContext(Dispatchers.IO) {
            Log.i(TAG, "[SEARCH_PROVIDER] Active Search Provider Selected: ${searchProvider.name}")
            Log.i(TAG, "Search Diagnostics -> Optimized Query: $query")
            
            lastSearchProviderSelected.value = searchProvider.name
            lastTavilyRequestStatus.value = "NONE"
            lastTavilyHttpCode.value = null
            lastAnswerSource.value = "LEGACY ORIGINAL"
            lastFallbackTriggered.value = "NO"

            if (searchProvider == com.example.domain.SearchProvider.TAVILY) {
                Log.i(TAG, "[TAVILY_SELECTED] Tavily Search Router triggered.")
                val enabledKeys = tavilyKeys.filter { it.isEnabled }
                Log.i(TAG, "[TAVILY_KEY_COUNT] Count of enabled Tavily keys in Keychain: ${enabledKeys.size}")
                
                if (enabledKeys.isEmpty()) {
                    Log.w(TAG, "[FALLBACK_TO_LEGACY] Search Provider: TAVILY, but 0 enabled keys found. Initiating silent fallback.")
                    lastSearchEngineUsed.value = "Legacy DDG Search"
                    lastTavilyFallbackOccurred.value = true
                    lastTavilyRequestStatus.value = "FAILED (0 Enabled Keys)"
                    lastAnswerSource.value = "LEGACY FALLBACK"
                    lastFallbackTriggered.value = "YES"
                    return@withContext performLegacyWebSearch(query)
                }
                
                var successContext: String? = null
                val client = OkHttpClient.Builder()
                    .connectTimeout(15, TimeUnit.SECONDS)
                    .readTimeout(15, TimeUnit.SECONDS)
                    .build()
                
                for ((index, key) in enabledKeys.withIndex()) {
                    val plainKey = key.getPlaintext()
                    Log.i(TAG, "Search Diagnostics -> Using Key: ${key.label} (Index: $index)")
                    
                    try {
                        val payload = org.json.JSONObject().apply {
                            put("api_key", plainKey)
                            put("query", query)
                            put("search_depth", "advanced")
                            put("include_raw_content", true)
                            put("max_results", 5)
                        }
                        
                        val requestBody = payload.toString().toRequestBody("application/json; charset=utf-8".toMediaTypeOrNull())
                        
                        val request = Request.Builder()
                            .url("https://api.tavily.com/search")
                            .post(requestBody)
                            .build()
                        
                        Log.i(TAG, "[TAVILY_REQUEST_SENT] Dispatching TAVILY POST request to Tavily endpoint with key label: '${key.label}'")
                        client.newCall(request).execute().use { response ->
                            val code = response.code
                            lastTavilyHttpCode.value = code
                            if (response.isSuccessful) {
                                Log.i(TAG, "[TAVILY_SUCCESS] Tavily API request returned successful prompt environment (HTTP ${response.code})")
                                lastSearchEngineUsed.value = "Tavily Retrieval"
                                lastTavilyFallbackOccurred.value = false
                                lastTavilyRequestStatus.value = "SUCCESS"
                                lastAnswerSource.value = "TAVILY"
                                lastFallbackTriggered.value = "NO"
                                val bodyStr = response.body?.string() ?: ""
                                val parsedObj = org.json.JSONObject(bodyStr)
                                val resultsJson = parsedObj.optJSONArray("results")
                                val tavilyAnswer = parsedObj.optString("answer")
                                
                                val resultsList = mutableListOf<String>()
                                if (resultsJson != null && resultsJson.length() > 0) {
                                    for (i in 0 until resultsJson.length()) {
                                        val singleRes = resultsJson.getJSONObject(i)
                                        val title = singleRes.optString("title")
                                        val url = singleRes.optString("url")
                                        
                                        // Priority fields: raw_content -> content
                                        val rawContent = singleRes.optString("raw_content")
                                        val content = singleRes.optString("content")
                                        
                                        val bestText = when {
                                            !rawContent.isNullOrBlank() -> rawContent
                                            !content.isNullOrBlank() -> content
                                            else -> "[No content snippet found]"
                                        }
                                        
                                        val cleanedText = if (bestText.length > 2000) {
                                            bestText.take(2000) + "... [truncated raw_content]"
                                        } else {
                                            bestText
                                        }
                                        
                                        resultsList.add("Title: $title\nURL: $url\nContent Source: ${if (!rawContent.isNullOrBlank()) "raw_content" else "content"}\nContent: $cleanedText")
                                    }
                                }
                                
                                val responseHeaderStr = "=== TAVILY SEARCH CONTEXT ===\n" +
                                        "Selected Provider: TAVILY\n" +
                                        "Using Key: ${key.label}\n" +
                                        (if (!tavilyAnswer.isNullOrBlank()) "Tavily Generated Summary: $tavilyAnswer\n\n" else "")
                                
                                val fullContext = responseHeaderStr + resultsList.joinToString("\n\n========================================\n\n")
                                successContext = fullContext
                            } else {
                                Log.w(TAG, "[TAVILY_FAILED] Tavily request failed with server/client HTTP code: $code")
                                lastTavilyRequestStatus.value = "FAILED"
                                lastAnswerSource.value = "LEGACY FALLBACK"
                                lastFallbackTriggered.value = "YES"
                            }
                        }
                        
                        if (successContext != null) {
                            return@withContext successContext!!
                        }
                    } catch (e: Exception) {
                        Log.e(TAG, "[TAVILY_FAILED] Tavily request encountered exception: ${e.message}")
                        lastTavilyRequestStatus.value = "FAILED"
                        lastTavilyHttpCode.value = if (lastTavilyHttpCode.value == null) -1 else lastTavilyHttpCode.value
                        lastAnswerSource.value = "LEGACY FALLBACK"
                        lastFallbackTriggered.value = "YES"
                    }
                }
                
                Log.w(TAG, "[FALLBACK_TO_LEGACY] All available/enabled Tavily API keys failed or were exhausted. Initiating final backup/fallback to Legacy Search.")
                lastSearchEngineUsed.value = "Legacy DDG Search"
                lastTavilyFallbackOccurred.value = true
                lastAnswerSource.value = "LEGACY FALLBACK"
                lastFallbackTriggered.value = "YES"
                return@withContext performLegacyWebSearch(query)
            } else {
                lastSearchEngineUsed.value = "Legacy DDG Search"
                lastTavilyFallbackOccurred.value = null
                lastAnswerSource.value = "LEGACY ORIGINAL"
                lastFallbackTriggered.value = "NO"
                return@withContext performLegacyWebSearch(query)
            }
        }
    }

    suspend fun testTavilyKeyDirect(keyVal: String): String {
        return withContext(Dispatchers.IO) {
            val client = OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(10, TimeUnit.SECONDS)
                .build()
            
            try {
                val payload = org.json.JSONObject().apply {
                    put("api_key", keyVal)
                    put("query", "test")
                    put("max_results", 1)
                }
                
                val requestBody = payload.toString().toRequestBody("application/json; charset=utf-8".toMediaTypeOrNull())
                
                val request = Request.Builder()
                    .url("https://api.tavily.com/search")
                    .post(requestBody)
                    .build()
                
                client.newCall(request).execute().use { response ->
                    when (response.code) {
                        200 -> "Valid"
                        401 -> "Invalid"
                        403 -> "Invalid"
                        429 -> "Rate Limited"
                        else -> "Network Error: HTTP ${response.code}"
                    }
                }
            } catch (e: java.io.IOException) {
                "Network Error: ${e.message}"
            } catch (e: Exception) {
                "Network Error"
            }
        }
    }

    suspend fun performLegacyWebSearch(query: String): String {
        return withContext(Dispatchers.IO) {
            try {
                Log.d(TAG, "[LEGACY_SEARCH_USED] Starting robust legacy web search for query: $query")
                val client = OkHttpClient()
                val requestBody = FormBody.Builder()
                    .add("q", query)
                    .build()
                val request = Request.Builder()
                    .url("https://lite.duckduckgo.com/lite/")
                    .post(requestBody)
                    .addHeader("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/115.0.0.0 Safari/537.36")
                    .build()
                
                val response = client.newCall(request).execute()
                val html = response.body?.string() ?: return@withContext "No results found."
                
                val document = Jsoup.parse(html)
                val searchResults = mutableListOf<SearchResult>()
                
                // Strategy 1: Standard DuckDuckGo Lite Table Parsing
                val rows = document.select("tr")
                var currentTitle = ""
                var currentUrl = ""
                
                for (row in rows) {
                    val titleLink = row.selectFirst("a.result-url, a.result-link")
                    if (titleLink != null) {
                        currentTitle = titleLink.text().trim()
                        currentUrl = titleLink.attr("href")
                        if (currentUrl.startsWith("//")) {
                            currentUrl = "https:\$currentUrl"
                        }
                    } else if (row.select(".result-snippet").isNotEmpty()) {
                        val snippet = row.selectFirst(".result-snippet")?.text()?.trim() ?: ""
                        if (currentTitle.isNotEmpty() && snippet.isNotEmpty()) {
                            searchResults.add(SearchResult(title = currentTitle, snippet = snippet, url = currentUrl))
                            currentTitle = "" // Reset
                            currentUrl = ""
                        }
                    }
                }
                
                // Strategy 2: Fallback for linear class pairings (if tables are removed)
                if (searchResults.isEmpty()) {
                    Log.w(TAG, "Strategy 1 failed. Trying Strategy 2.")
                    val urlElements = document.select("a.result-url, a.result-link")
                    val snippetElements = document.select(".result-snippet")
                    val limit = minOf(urlElements.size, snippetElements.size)
                    for (i in 0 until limit) {
                        val title = urlElements[i].text().trim()
                        var url = urlElements[i].attr("href")
                        if (url.startsWith("//")) url = "https:$url"
                        val snippet = snippetElements[i].text().trim()
                        if (title.isNotEmpty() && snippet.isNotEmpty()) {
                            searchResults.add(SearchResult(title, snippet, url))
                        }
                    }
                }

                // Strategy 3: Nuke/Scrape fallback if classes changed entirely
                if (searchResults.isEmpty()) {
                    Log.w(TAG, "Strategy 2 failed. Attempting pure text extraction fallback.")
                    val rawText = document.body().text()
                    // If we can't get structured snippets, we just provide the raw text dump from the body 
                    // which contains the results, truncating it to fit in the context window.
                    if (rawText.length > 200) {
                        val truncated = rawText.take(2000)
                        return@withContext "Raw Search Content Extract:\n$truncated"
                    }
                    return@withContext "The web search was performed successfully, but I was unable to parse the results due to unexpected layout changes. No information could be extracted, Sir."
                }
                
                // Result Ranking (Source Quality, Relevance)
                val rankedResults = searchResults.sortedByDescending { rankResult(it, query) }
                
                Log.d(TAG, "Diagnostics -> Extracted ${rankedResults.size} results successfully.")
                
                val topSix = rankedResults.take(6)
                val formattedResults = topSix.joinToString("\n\n") { result ->
                    "Title: ${result.title}\nSnippet: ${result.snippet}\nLink: ${result.url}"
                }
                
                // STAGE 2 & 3: Multi-Stage deep content extraction for the top 3 results
                val topThree = rankedResults.take(3)
                val deepPageContents = if (topThree.isNotEmpty()) {
                    Log.d(TAG, "Executing deep webpage content extraction for ${topThree.size} top results.")
                    try {
                        val deferredList = topThree.map { result ->
                            async {
                                val content = fetchPageContent(client, result.url)
                                "Title: ${result.title}\nURL: ${result.url}\nExtracted Content:\n$content"
                            }
                        }
                        deferredList.awaitAll().joinToString("\n\n========================================\n\n")
                    } catch (e: Exception) {
                        Log.e(TAG, "Error in second-stage parallel fetching: ${e.message}", e)
                        "Failed to fetch deep webpage contents due to an error: ${e.message}"
                    }
                } else {
                    "No high-relevance deep sources found."
                }
                
                "Search Context Provided by External Index:\n$formattedResults\n\n" +
                        "=== DEEP WEBPAGE CONTENT HARVESTED (STAGES 2, 3 & 4) ===\n\n$deepPageContents"
            } catch (e: Exception) {
                Log.e(TAG, "Search failed: ${e.message}", e)
                "Search failed due to internal parsing or network error, Sir."
            }
        }
    }

    private suspend fun fetchPageContent(client: OkHttpClient, url: String): String {
        return withContext(Dispatchers.IO) {
            try {
                if (url.isBlank() || !url.startsWith("http")) {
                    return@withContext "[Skipped: Invalid URL]"
                }
                
                Log.d(TAG, "Scraping webpage text from: $url")
                val customTimeoutClient = client.newBuilder()
                    .connectTimeout(5, TimeUnit.SECONDS)
                    .readTimeout(5, TimeUnit.SECONDS)
                    .writeTimeout(5, TimeUnit.SECONDS)
                    .build()
                
                val request = Request.Builder()
                    .url(url)
                    .addHeader("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/115.0.0.0 Safari/537.36")
                    .build()
                
                customTimeoutClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        return@withContext "HTTP ${response.code} (Could not retrieve page content)"
                    }
                    val html = response.body?.string() ?: return@withContext "[Empty Body]"
                    val doc = Jsoup.parse(html)
                    
                    // Remove menus, footer/headers, script, style, ads etc.
                    doc.select("script, style, noscript, svg, iframe, header, footer, nav, aside, head, .menu, .navigation, .footer, .header, .nav, .sidebar, .ads, .ad, [role=banner], [role=navigation], [role=contentinfo]").remove()
                    
                    val body = doc.body() ?: return@withContext "[Unable to parse body content]"
                    
                    // Select paragraph text, headers, and grid tables
                    val elements = body.select("p, h1, h2, h3, h4, li, tr, td, th")
                    val lines = mutableListOf<String>()
                    for (element in elements) {
                        val text = element.ownText().trim()
                        if (text.isNotEmpty() && text.length > 5) {
                            lines.add(text)
                        } else {
                            val combinedText = element.text().trim()
                            // If it's a dense small text in tables or lists, keep it
                            if (combinedText.isNotEmpty() && combinedText.length > 2 && element.children().size <= 3) {
                                lines.add(combinedText)
                            }
                        }
                    }
                    
                    var extractedText = lines.distinct().joinToString(" ")
                    if (extractedText.length < 150) {
                        // Fallback: take raw clean body text
                        val fbLines = body.text().split("\n").map { it.trim() }.filter { it.length > 15 }
                        extractedText = fbLines.take(30).joinToString(" ")
                    }
                    
                    val cleanText = extractedText.replace(Regex("\\s+"), " ").trim()
                    
                    if (cleanText.isEmpty()) {
                        "[No readable text content found on page]"
                    } else if (cleanText.length > 2500) {
                        cleanText.take(2500) + "... [truncated]"
                    } else {
                        cleanText
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error fetching page content for $url: ${e.message}")
                "Error harvesting webpage content: ${e.localizedMessage}"
            }
        }
    }

    private fun rankResult(result: SearchResult, originalQuery: String): Int {
        var score = 0
        val lowerUrl = result.url.lowercase()
        val lowerSnippet = result.snippet.lowercase()
        val lowerTitle = result.title.lowercase()
        
        // 1. Boost Official/Major Sources
        val highAuthorityDomains = listOf(
            "wikipedia.org", "bbc.com/sport", "bbc.co.uk", "espn.com", "reuters.com", "apnews.com",
            "fifa.com", "olympics.com", "nba.com", "nfl.com", "skysports.com", "gov.", "weather.com"
        )
        if (highAuthorityDomains.any { lowerUrl.contains(it) }) {
            score += 50
        }
        
        // Minor boost for general trusted news
        val trustedDomains = listOf("nytimes.com", "cnn.com", "forbes.com", "bloomberg.com", "theguardian.com")
        if (trustedDomains.any { lowerUrl.contains(it) }) {
            score += 30
        }

        // 2. Penalize likely spam/low quality
        val lowQualityDomains = listOf("pinterest.com", "quora.com", "reddit.com", "yahoo.com/answers", "tiktok.com")
        if (lowQualityDomains.any { lowerUrl.contains(it) }) {
            score -= 20
        }
        
        // 3. Relevance (Word match)
        val queryWords = originalQuery.lowercase().split(Regex("\\s+")).filter { it.length > 2 }
        for (word in queryWords) {
            if (lowerTitle.contains(word)) score += 5
            if (lowerSnippet.contains(word)) score += 2
        }

        // 4. Recency signals (heuristics based on text)
        val recencyKeywords = listOf("hours ago", "mins ago", "days ago", "today", "live", "breaking")
        if (recencyKeywords.any { lowerSnippet.contains(it) }) {
            score += 15
        }
        
        return score
    }

    suspend fun extractAnswerWithLLM(
        query: String, 
        searchResults: String, 
        memoryContext: String, 
        groqRepo: GroqRepository,
        sessionId: String,
        chatRepo: com.example.domain.ChatRepository
    ): String {
        val calendar = java.util.Calendar.getInstance()
        val currentYear = calendar.get(java.util.Calendar.YEAR)
        val sdf = java.text.SimpleDateFormat("EEEE, MMMM dd, yyyy HH:mm:ss z", java.util.Locale.US)
        val formattedDateTime = sdf.format(calendar.time)

        val searchAugmentedPrompt = """
            You are Jarvis, an advanced and intelligent AI assistant inspired by Iron Man's JARVIS system.
            The user asked: "$query"
            
            Current Date/Time: $formattedDateTime (Year: $currentYear)
            Use this current date and time context to understand and resolve relative terms like "recent", "latest", "today", "yesterday", "this week", "this month", "this year", or current ongoing events (e.g., if the current year is 2026, the FIFA World Cup 2026 is ongoing).
            
            You have just performed a web search. Read ALL the provided Search Results and extract the answer.
            
            CRITICAL RULES:
            - Address the user as "Sir".
            - ACCURACY OVER CONFIDENCE: Base your answer strictly on the provided search results.
            - NEVER INVENT FACTS: Never guess scores, prices, schedules, rankings, or statistics.
            - EXPLICIT UNCERTAINTY: If the evidence is weak, or if multiple search results disagree, explicitly state that the information could not be verified or is uncertain.
            - DO NOT tell the user to read the links. Do NOT list the links.
            - Provide a short, concise, natural answer. Extract real-time scores, temperatures, prices, and facts only if they are clearly supported by the results.
            - Do not mention the words "Search Results" or "External Index".
            
            USER MEMORY DATA:
            $memoryContext

            PULLED SEARCH KNOWLEDGE BASE:
            $searchResults
        """.trimIndent()

        val searchHistory = chatRepo.getMessagesSync(sessionId)
        val apiMessages = searchHistory
            .filter { it.content.isNotBlank() }
            .map { com.example.data.remote.Message(role = it.role, content = it.content) }
        
        return groqRepo.sendChatV1(
            model = "llama-3.1-8b-instant",
            messages = apiMessages,
            systemPrompt = searchAugmentedPrompt
        )
    }
}
