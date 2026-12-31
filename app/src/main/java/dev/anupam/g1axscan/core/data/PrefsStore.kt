package dev.anupam.g1axscan.core.data

import android.content.Context
import dev.anupam.g1axscan.core.designsystem.ThemeMode

enum class AiProvider(val label: String, val defaultBaseUrl: String, val defaultModel: String, val keyUrl: String) {
    OPENAI("OpenAI-compatible", "https://api.openai.com/v1", "gpt-4o-mini", "https://platform.openai.com/api-keys"),
    ANTHROPIC("Anthropic", "https://api.anthropic.com/v1", "claude-3-5-sonnet-latest", "https://console.anthropic.com/settings/keys"),
    GEMINI("Gemini", "https://generativelanguage.googleapis.com/v1beta", "gemini-2.0-flash", "https://aistudio.google.com/apikey")
}

data class AppPrefs(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val autoCapture: Boolean = true,
    val gridOverlay: Boolean = false,
    val hapticsEnabled: Boolean = true,
    val hindiOcrEnabled: Boolean = true,
    val keepPdfText: Boolean = true,
    val defaultFilter: String = "ENHANCE",
    val aiProvider: AiProvider = AiProvider.GEMINI,
    val aiBaseUrl: String = AiProvider.GEMINI.defaultBaseUrl,
    val aiModel: String = AiProvider.GEMINI.defaultModel,
    val launchCount: Int = 0,
    val lastDonatePromptAt: Long = 0L
)

class PrefsStore(context: Context) {
    private val prefs = context.getSharedPreferences("g1axscan_prefs", Context.MODE_PRIVATE)

    fun load(): AppPrefs {
        val theme = runCatching {
            ThemeMode.valueOf(prefs.getString("theme_mode", ThemeMode.DARK.name) ?: ThemeMode.DARK.name)
        }.getOrDefault(ThemeMode.DARK)
        val provider = runCatching {
            AiProvider.valueOf(prefs.getString("ai_provider", AiProvider.GEMINI.name) ?: AiProvider.GEMINI.name)
        }.getOrDefault(AiProvider.GEMINI)
        return AppPrefs(
            themeMode = theme,
            autoCapture = prefs.getBoolean("auto_capture", true),
            gridOverlay = prefs.getBoolean("grid_overlay", false),
            hapticsEnabled = prefs.getBoolean("haptics", true),
            hindiOcrEnabled = prefs.getBoolean("hindi_ocr", true),
            keepPdfText = prefs.getBoolean("keep_pdf_text", true),
            defaultFilter = prefs.getString("default_filter_v2", "ENHANCE") ?: "ENHANCE",
            aiProvider = provider,
            aiBaseUrl = prefs.getString("ai_base_url", provider.defaultBaseUrl) ?: provider.defaultBaseUrl,
            aiModel = prefs.getString("ai_model", provider.defaultModel) ?: provider.defaultModel,
            launchCount = prefs.getInt("launch_count", 0),
            lastDonatePromptAt = prefs.getLong("last_donate_prompt_at", 0L)
        )
    }

    fun save(value: AppPrefs) {
        prefs.edit()
            .putString("theme_mode", value.themeMode.name)
            .putBoolean("auto_capture", value.autoCapture)
            .putBoolean("grid_overlay", value.gridOverlay)
            .putBoolean("haptics", value.hapticsEnabled)
            .putBoolean("hindi_ocr", value.hindiOcrEnabled)
            .putBoolean("keep_pdf_text", value.keepPdfText)
            .putString("default_filter_v2", value.defaultFilter)
            .putString("ai_provider", value.aiProvider.name)
            .putString("ai_base_url", value.aiBaseUrl)
            .putString("ai_model", value.aiModel)
            .putInt("launch_count", value.launchCount)
            .putLong("last_donate_prompt_at", value.lastDonatePromptAt)
            .apply()
    }
}
