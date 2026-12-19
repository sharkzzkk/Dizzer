package dev.shark.dizzer.playback

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Encrypted storage for the user's optional Groq API key. */
object GroqSettings {

    private const val FILE_NAME = "groq_secure"
    private const val KEY_API = "api_key"
    private var prefs: android.content.SharedPreferences? = null

    private val _apiKey = MutableStateFlow("")
    val apiKey: StateFlow<String> = _apiKey.asStateFlow()

    fun attach(context: Context) {
        if (prefs != null) return
        val master = MasterKey.Builder(context.applicationContext)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        prefs = EncryptedSharedPreferences.create(
            context.applicationContext,
            FILE_NAME,
            master,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
        _apiKey.value = prefs?.getString(KEY_API, null).orEmpty()
    }

    fun setApiKey(value: String) {
        val clean = value.trim()
        _apiKey.value = clean
        prefs?.edit()?.putString(KEY_API, clean)?.apply()
    }
}
