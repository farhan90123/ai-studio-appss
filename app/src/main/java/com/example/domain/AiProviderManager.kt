package com.example.domain
 
import android.content.Context
import com.example.data.CryptoHelper
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.util.UUID
 
enum class AiProvider {
    GROQ,
    GEMINI,
    OPENROUTER
}
 
enum class SearchProvider {
    LEGACY,
    TAVILY
}
 
data class ApiKey(
    val id: String = UUID.randomUUID().toString(),
    val encryptedKeyVal: String,
    val isEnabled: Boolean = true,
    val label: String = ""
) {
    fun getPlaintext(): String {
        return CryptoHelper.decrypt(encryptedKeyVal)
    }
}
 
class AiProviderManager(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("jarvis_ai_providers_v2", Context.MODE_PRIVATE)
    private val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
    private val listType = Types.newParameterizedType(List::class.java, Map::class.java)
    private val jsonAdapter = moshi.adapter<List<Map<String, Any>>>(listType)
 
    fun getSelectedProvider(): AiProvider {
        val name = prefs.getString("selected_provider", AiProvider.GROQ.name) ?: AiProvider.GROQ.name
        return try {
            AiProvider.valueOf(name)
        } catch (e: Exception) {
            AiProvider.GROQ
        }
    }

    fun setSelectedProvider(provider: AiProvider) {
        prefs.edit().putString("selected_provider", provider.name).apply()
    }

    fun getModelsForProvider(provider: AiProvider): List<String> {
        return when (provider) {
            AiProvider.GROQ -> listOf(
                "llama-3.1-8b-instant",
                "llama-3.3-70b-versatile",
                "deepseek-r1-distill-llama"
            )
            AiProvider.GEMINI -> listOf(
                "gemini-2.5-flash",
                "gemini-2.5-pro"
            )
            AiProvider.OPENROUTER -> listOf(
                "meta-llama/llama-3.3-70b-instruct:free",
                "google/gemini-2.5-flash",
                "deepseek/deepseek-r1",
                "openai/gpt-4o-mini",
                "custom"
            )
        }
    }

    fun getSelectedModel(provider: AiProvider): String {
        val defaultModel = when (provider) {
            AiProvider.GROQ -> "llama-3.1-8b-instant"
            AiProvider.GEMINI -> "gemini-2.5-flash"
            AiProvider.OPENROUTER -> "meta-llama/llama-3.3-70b-instruct:free"
        }
        val stored = prefs.getString("selected_model_${provider.name}", defaultModel) ?: defaultModel
        if (provider == AiProvider.OPENROUTER && stored == "custom") {
            return getCustomOpenRouterModel()
        }
        return stored
    }

    fun setSelectedModel(provider: AiProvider, model: String) {
        if (provider == AiProvider.OPENROUTER && model != "meta-llama/llama-3.3-70b-instruct:free" && 
            model != "google/gemini-2.5-flash" && model != "deepseek/deepseek-r1" && model != "openai/gpt-4o-mini" && model != "custom") {
            prefs.edit()
                .putString("selected_model_${provider.name}", "custom")
                .putString("custom_openrouter_model", model)
                .apply()
        } else {
            prefs.edit().putString("selected_model_${provider.name}", model).apply()
        }
    }

    fun getCustomOpenRouterModel(): String {
        return prefs.getString("custom_openrouter_model", "meta-llama/llama-3.3-70b-instruct:free") ?: "meta-llama/llama-3.3-70b-instruct:free"
    }

    fun getApiKeys(provider: AiProvider): List<ApiKey> {
        val json = prefs.getString("keys_${provider.name}", null) ?: return emptyList()
        return try {
            val rawList = jsonAdapter.fromJson(json) ?: return emptyList()
            rawList.map { map ->
                ApiKey(
                    id = map["id"] as? String ?: UUID.randomUUID().toString(),
                    encryptedKeyVal = map["encryptedKeyVal"] as? String ?: "",
                    isEnabled = map["isEnabled"] as? Boolean ?: true,
                    label = map["label"] as? String ?: ""
                )
            }
        } catch (e: Exception) {
            android.util.Log.e("AiProviderManager", "Error parsing keys: ${e.message}")
            emptyList()
        }
    }

    private fun saveApiKeys(provider: AiProvider, keys: List<ApiKey>) {
        val rawList = keys.map { key ->
            mapOf(
                "id" to key.id,
                "encryptedKeyVal" to key.encryptedKeyVal,
                "isEnabled" to key.isEnabled,
                "label" to key.label
            )
        }
        val json = jsonAdapter.toJson(rawList)
        prefs.edit().putString("keys_${provider.name}", json).apply()
    }

    fun addApiKey(provider: AiProvider, keyText: String, label: String = "") {
        val keys = getApiKeys(provider).toMutableList()
        val encrypted = CryptoHelper.encrypt(keyText)
        val shortLabel = if (label.isNotBlank()) label else "Key ${keys.size + 1}"
        keys.add(ApiKey(encryptedKeyVal = encrypted, label = shortLabel))
        saveApiKeys(provider, keys)
    }

    fun updateApiKey(provider: AiProvider, keyId: String, keyText: String, isEnabled: Boolean, label: String) {
        val keys = getApiKeys(provider).map { key ->
            if (key.id == keyId) {
                val encrypted = if (keyText.startsWith("******") || keyText.isBlank()) key.encryptedKeyVal else CryptoHelper.encrypt(keyText)
                key.copy(encryptedKeyVal = encrypted, isEnabled = isEnabled, label = label)
            } else {
                key
            }
        }
        saveApiKeys(provider, keys)
    }

    fun removeApiKey(provider: AiProvider, keyId: String) {
        val keys = getApiKeys(provider).filter { it.id != keyId }
        saveApiKeys(provider, keys)
    }

    fun toggleApiKey(provider: AiProvider, keyId: String) {
        val keys = getApiKeys(provider).map { key ->
            if (key.id == keyId) key.copy(isEnabled = !key.isEnabled) else key
        }
        saveApiKeys(provider, keys)
    }

    // --- Search Provider Preference ---
    fun getSelectedSearchProvider(): SearchProvider {
        val name = prefs.getString("selected_search_provider", SearchProvider.LEGACY.name) ?: SearchProvider.LEGACY.name
        return try {
            SearchProvider.valueOf(name)
        } catch (e: Exception) {
            SearchProvider.LEGACY
        }
    }

    fun setSelectedSearchProvider(provider: SearchProvider) {
        prefs.edit().putString("selected_search_provider", provider.name).apply()
    }

    // --- Tavily Keys Vault ---
    fun getTavilyKeys(): List<ApiKey> {
        val json = prefs.getString("keys_tavily", null) ?: return emptyList()
        return try {
            val rawList = jsonAdapter.fromJson(json) ?: return emptyList()
            rawList.map { map ->
                ApiKey(
                    id = map["id"] as? String ?: UUID.randomUUID().toString(),
                    encryptedKeyVal = map["encryptedKeyVal"] as? String ?: "",
                    isEnabled = map["isEnabled"] as? Boolean ?: true,
                    label = map["label"] as? String ?: ""
                )
            }
        } catch (e: Exception) {
            android.util.Log.e("AiProviderManager", "Error parsing tavily keys: ${e.message}")
            emptyList()
        }
    }

    private fun saveTavilyKeys(keys: List<ApiKey>) {
        val rawList = keys.map { key ->
            mapOf(
                "id" to key.id,
                "encryptedKeyVal" to key.encryptedKeyVal,
                "isEnabled" to key.isEnabled,
                "label" to key.label
            )
        }
        val json = jsonAdapter.toJson(rawList)
        prefs.edit().putString("keys_tavily", json).apply()
    }

    fun addTavilyKey(keyText: String, label: String = "") {
        val keys = getTavilyKeys().toMutableList()
        val encrypted = CryptoHelper.encrypt(keyText)
        val shortLabel = if (label.isNotBlank()) label else "Key ${keys.size + 1}"
        keys.add(ApiKey(encryptedKeyVal = encrypted, label = shortLabel))
        saveTavilyKeys(keys)
    }

    fun updateTavilyKey(keyId: String, keyText: String, isEnabled: Boolean, label: String) {
        val keys = getTavilyKeys().map { key ->
            if (key.id == keyId) {
                val encrypted = if (keyText.startsWith("******") || keyText.isBlank()) key.encryptedKeyVal else CryptoHelper.encrypt(keyText)
                key.copy(encryptedKeyVal = encrypted, isEnabled = isEnabled, label = label)
            } else {
                key
            }
        }
        saveTavilyKeys(keys)
    }

    fun removeTavilyKey(keyId: String) {
        val keys = getTavilyKeys().filter { it.id != keyId }
        saveTavilyKeys(keys)
    }

    fun toggleTavilyKey(keyId: String) {
        val keys = getTavilyKeys().map { key ->
            if (key.id == keyId) key.copy(isEnabled = !key.isEnabled) else key
        }
        saveTavilyKeys(keys)
    }

    // --- High-Level Future-Proof System Preferences ---
    fun getPreferredLanguage(): String {
        return prefs.getString("preferred_language", "en") ?: "en"
    }

    fun setPreferredLanguage(lang: String) {
        prefs.edit().putString("preferred_language", lang).apply()
    }

    fun getAutoSpeak(): Boolean {
        return prefs.getBoolean("auto_speak", true)
    }

    fun setAutoSpeak(enabled: Boolean) {
        prefs.edit().putBoolean("auto_speak", enabled).apply()
    }

    fun getVoiceName(): String {
        return prefs.getString("voice_name", "Male Jarvis") ?: "Male Jarvis"
    }

    fun setVoiceName(name: String) {
        prefs.edit().putString("voice_name", name).apply()
    }
}
