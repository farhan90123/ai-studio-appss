package com.example.domain

import android.util.Log

object SearchDecisionEngine {
    private const val TAG = "JarvisSearchEngine"

    enum class SearchConfidence {
        FORCE_SEARCH,
        OPTIONAL_SEARCH,
        SKIP_SEARCH
    }

    /**
     * Analyzes a user query using heuristics to determine if a web search MUST be forced.
     * This acts as a safety net if the LLM Central Brain fails to classify it as a SEARCH_REQUEST.
     */
    fun evaluateQueryHeuristics(query: String): SearchConfidence {
        val normalized = query.lowercase().trim()

        val calendar = java.util.Calendar.getInstance()
        val sdf = java.text.SimpleDateFormat("EEEE, MMMM dd, yyyy HH:mm:ss z", java.util.Locale.US)
        val formattedDateTime = sdf.format(calendar.time)
        Log.d(TAG, "Evaluating query heuristics with context [$formattedDateTime] for query: $query")

        // 0. Strong Search Indicators
        val strongSearchIndicators = listOf(
            "recent", "recently", "this week", "this month", "score", "scores",
            "match result", "transfer news", "injury update", "lineup",
            "standings", "table", "fixtures", "live score"
        )
        if (strongSearchIndicators.any { normalized.contains(it) }) {
            Log.d(TAG, "Search forced: Strong search indicator detected.")
            return SearchConfidence.FORCE_SEARCH
        }

        // 1. Explicit search requests
        val explicitSearchPhrases = listOf(
            "search the web", "look up", "google", "search for", "find out", "check online"
        )
        if (explicitSearchPhrases.any { normalized.contains(it) }) {
            Log.d(TAG, "Search forced: Explicit search phrase detected.")
            return SearchConfidence.FORCE_SEARCH
        }

        // 2. Weather
        val weatherKeywords = listOf("weather", "temperature", "forecast", "raining", "snowing", "how hot", "how cold")
        if (weatherKeywords.any { normalized.contains(it) }) {
            Log.d(TAG, "Search forced: Weather keyword detected.")
            return SearchConfidence.FORCE_SEARCH
        }

        // 3. Sports & Matches
        val sportsKeywords = listOf("score", "match", "game", "won", "winning", "tournament", "championship", "fixture", "schedule", "standings")
        val sportsEntities = listOf(
            "cricket", "football", "soccer", "tennis", "basketball", "messi", "ronaldo", "neymar",
            "fifa", "icc", "bcci", "real madrid", "barcelona", "ipl", "bpl", "world cup", "argentina", "brazil"
        )
        if (sportsKeywords.any { normalized.contains(it) } || sportsEntities.any { normalized.contains(it) }) {
            Log.d(TAG, "Search forced: Sports/Match context detected.")
            return SearchConfidence.FORCE_SEARCH
        }

        // 4. Time-sensitive & Current events (Prices, News, Future)
        val timeSensitiveKeywords = listOf("price of", "stock", "crypto", "bitcoin", "news", "today", "current", "latest", "upcoming", "future", "release date", "when is")
        if (timeSensitiveKeywords.any { normalized.contains(it) }) {
            Log.d(TAG, "Search forced: Time-sensitive keyword detected.")
            return SearchConfidence.FORCE_SEARCH
        }

        // 5. Future Events & Competitions
        val futureEventKeywords = listOf("will", "play", "participate", "selected", "confirmed", "eligible", "squad", "roster", "world cup", "tournament", "olympics")
        // To avoid triggering on simple conversational "will" or "play" we match words or combinations loosely if required, 
        // but as per instructions we add them as triggers.
        // Doing a simple boundary check for common words like "will" or "play" to avoid partial word match (e.g. "willing", "playback").
        val futureEventRegex = futureEventKeywords.joinToString("|") { "\\b$it\\b" }.toRegex()
        if (futureEventRegex.containsMatchIn(normalized)) {
            Log.d(TAG, "Search forced: Future event keyword detected.")
            return SearchConfidence.FORCE_SEARCH
        }

        // 6. Rankings & Statistics
        val statsKeywords = listOf("population of", "net worth", "highest", "lowest", "richest", "fastest", "tallest")
        if (statsKeywords.any { normalized.contains(it) }) {
            Log.d(TAG, "Search forced: Dynamic statistic keyword detected.")
            return SearchConfidence.FORCE_SEARCH
        }

        return SearchConfidence.OPTIONAL_SEARCH
    }

    /**
     * Decides if a search should be executed based on Central Brain output and the Heuristics Engine.
     */
    fun shouldPerformSearch(centralCategory: String, centralSearchConfidence: Double, query: String): Boolean {
        // If the central brain is absolutely sure it's a search
        if (centralCategory == "SEARCH_REQUEST" || centralCategory == "REAL_TIME_SEARCH" || centralSearchConfidence >= 0.7) {
            Log.d(TAG, "Search Approved: Central Brain requested search (Category: ${centralCategory}, Confidence: $centralSearchConfidence)")
            return true
        }

        // Otherwise, consult the heuristic engine
        val heuristicResult = evaluateQueryHeuristics(query)
        if (heuristicResult == SearchConfidence.FORCE_SEARCH) {
            Log.d(TAG, "Search Approved: Heuristics engine forced a search over Central Brain.")
            return true
        }

        Log.d(TAG, "Search Denied: Neither brain nor heuristics found it necessary.")
        return false
    }
}
