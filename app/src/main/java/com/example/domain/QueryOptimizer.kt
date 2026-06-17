package com.example.domain

import android.util.Log

object QueryOptimizer {
    private const val TAG = "JarvisQueryOptimizer"

    /**
     * Attempts to optimize a conversational query into a cleaner search query using heuristics.
     * Only invokes the LLM if the query is overly long, conversational, ambiguous, or complex.
     */
    suspend fun optimizeQuery(query: String, groqRepo: GroqRepository): String {
        val normalized = query.trim()
        val lower = normalized.lowercase()
        val wordCount = normalized.split(Regex("\\s+")).size

        // Heuristics Check: if it's very short and direct, leave it as is or do simple cleaning.
        // E.g., "Bitcoin price", "Brazil last match", "Weather in London"
        
        // Remove common conversational fillers
        var heuristicOptimized = lower
            .removePrefix("can you tell me ")
            .removePrefix("jarvis ")
            .removePrefix("what is ")
            .removePrefix("what's ")
            .removePrefix("who is ")
            .removePrefix("who's ")
            .removePrefix("search for ")
            .removePrefix("look up ")
            .removePrefix("could you check ")
            .trim()
        
        // Remove trailing question marks
        heuristicOptimized = heuristicOptimized.removeSuffix("?")

        val hasTemporalOrSports = listOf(
            "recent", "recently", "latest", "today", "yesterday", "this week", "this month", "score", "scores",
            "match", "game", "won", "winning", "tournament", "championship", "fixture", "schedule", "standings",
            "table", "fixtures", "live score", "transfer news", "injury update", "lineup", "news", "update"
        ).any { lower.contains(it) }

        // If after cleaning it's simple enough (e.g. <= 6 words), and NOT sports/temporal/news, use it directly.
        if (wordCount <= 6 && !lower.contains(" and ") && !lower.contains(" but ") && !lower.contains(" if ") && !hasTemporalOrSports) {
            Log.d(TAG, "Using heuristic query optimization: $heuristicOptimized")
            return heuristicOptimized
        }

        // If query contains multiple clauses, is long, conversational, ambiguous, OR is a sports/news query, fallback to LLM.
        Log.d(TAG, "Query complex, sports-focused, or long. Invoking LLM for query optimization...")
        return optimizeWithLLM(query, groqRepo)
    }

    private suspend fun optimizeWithLLM(query: String, groqRepo: GroqRepository): String {
        val calendar = java.util.Calendar.getInstance()
        val currentYear = calendar.get(java.util.Calendar.YEAR)
        val sdf = java.text.SimpleDateFormat("EEEE, MMMM dd, yyyy HH:mm:ss z", java.util.Locale.US)
        val formattedDateTime = sdf.format(calendar.time)

        val optimizationPrompt = """
            You are a search query extraction engine.
            Convert the following user utterance into a highly optimized, precise Google search text query.
            Do NOT answer the question. Reply ONLY with the optimized search query.
            
            Current Date/Time: $formattedDateTime (Year: $currentYear)
            Use this current date and time context to understand and resolve relative terms like "recent", "latest", "today", "yesterday", "this week", "this month", "this year".
            
            SPORTS/NEWS ENHANCEMENT RULES:
            - If the query is about sports, match results, news, scores, or injury updates for teams/athletes (e.g. Argentina, Brazil, Messi, Neymar, football, cricket):
              1. Dynamically append the current year ($currentYear) or the current ongoing major tournament if relevant (for example, in 2026, the "FIFA World Cup 2026" is ongoing).
              2. Ensure the optimized search query explicitly targets the key pieces of information needed: "latest match result", "score", "opponent", "date", or "winner" to retrieve high-quality search results.
              3. Keep it brief but highly targeted for web search.
            
            Example 1: "Hey Jarvis, could you tell me who won the last world cup?" -> "last fifa world cup winner"
            Example 2: "What is the capital of France and what's the weather there right now?" -> "capital of France weather"
            Example 3: "Check if Neymar is going to be playing for the Brazilian team in 2026." -> "Neymar play Brazil World Cup 2026"
            Example 4: "Tell me about recent football match of Argentina" (in 2026) -> "Argentina latest football match result FIFA World Cup 2026 score opponent date"
            Example 5: "Brazil latest game" (in 2026) -> "Brazil latest football match result FIFA World Cup 2026 score opponent date"
            Example 6: "Neymar news" (in 2026) -> "Neymar latest news injury transfer update 2026"
            
            User Utterance: "$query"
        """.trimIndent()

        return try {
            val response = groqRepo.sendChatV1(
                model = "llama-3.1-8b-instant",
                messages = listOf(com.example.data.remote.Message(role = "user", content = "Optimize the query: $query")),
                systemPrompt = optimizationPrompt
            )
            val cleanResponse = response.trim().removeSurrounding("\"").removeSurrounding("'")
            Log.d(TAG, "LLM optimized query: $cleanResponse")
            if (cleanResponse.isNotEmpty()) cleanResponse else query
        } catch (e: Exception) {
            Log.e(TAG, "LLM optimization failed. Falling back to original. ${e.message}")
            query
        }
    }
}
