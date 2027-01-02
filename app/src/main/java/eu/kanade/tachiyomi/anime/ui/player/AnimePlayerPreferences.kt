package eu.kanade.tachiyomi.anime.ui.player

import android.content.Context

class AnimePlayerPreferences(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("anime_player_preferences", Context.MODE_PRIVATE)

    var engine: String
        get() = prefs.getString(KEY_ENGINE, ENGINE_MPV) ?: ENGINE_MPV
        set(value) = prefs.edit().putString(KEY_ENGINE, value).apply()

    var autoNext: Boolean
        get() = prefs.getBoolean(KEY_AUTO_NEXT, true)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_NEXT, value).apply()

    var autoSkipIntro: Boolean
        get() = prefs.getBoolean(KEY_AUTO_SKIP_INTRO, true)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_SKIP_INTRO, value).apply()

    var speed: Float
        get() = prefs.getFloat(KEY_SPEED, 1f)
        set(value) = prefs.edit().putFloat(KEY_SPEED, value).apply()

    var subtitleScale: Float
        get() = prefs.getFloat(KEY_SUB_SCALE, 1f)
        set(value) = prefs.edit().putFloat(KEY_SUB_SCALE, value).apply()

    var subtitleDelay: Float
        get() = prefs.getFloat(KEY_SUB_DELAY, 0f)
        set(value) = prefs.edit().putFloat(KEY_SUB_DELAY, value).apply()

    companion object {
        const val ENGINE_MPV = "mpv"
        const val ENGINE_EXO = "exo"

        private const val KEY_ENGINE = "engine"
        private const val KEY_AUTO_NEXT = "auto_next"
        private const val KEY_AUTO_SKIP_INTRO = "auto_skip_intro"
        private const val KEY_SPEED = "speed"
        private const val KEY_SUB_SCALE = "subtitle_scale"
        private const val KEY_SUB_DELAY = "subtitle_delay"
    }
}
