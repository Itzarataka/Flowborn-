package com.example.data.discord

import android.app.Activity
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.discord.socialsdk.DiscordSocialSdkInit
import com.example.BuildConfig

object DiscordPresenceManager {
    private const val CALLBACK_INTERVAL_MS = 500L

    private val mainHandler = Handler(Looper.getMainLooper())
    private var started = false
    private var stopping = false
    private var nativeLoaded = false
    private var details = "Browsing Flowborn"
    private var state = ""

    private val callbackPump = object : Runnable {
        override fun run() {
            nativeRunCallbacks()
            if (started) {
                mainHandler.postDelayed(this, CALLBACK_INTERVAL_MS)
            } else if (stopping) {
                if (nativeIsDisconnected()) {
                    stopping = false
                } else {
                    mainHandler.postDelayed(this, CALLBACK_INTERVAL_MS)
                }
            }
        }
    }

    fun setEnabled(activity: Activity, enabled: Boolean) {
        if (enabled) start(activity) else stop()
    }

    fun start(activity: Activity) {
        if (!isDiscordInstalled(activity)) {
            Log.i("FlowbornDiscord", "Rich Presence unavailable: Discord is not installed")
            return
        }

        val applicationId = BuildConfig.DISCORD_CLIENT_ID.toLongOrNull()
        if (applicationId == null || applicationId <= 0) {
            Log.w("FlowbornDiscord", "Rich Presence disabled: Discord application ID is invalid")
            return
        }

        DiscordSocialSdkInit.setEngineActivity(activity)
        if (!nativeLoaded) {
            System.loadLibrary("flowborn_discord")
            nativeLoaded = true
        }
        if (started) {
            nativeUpdatePresence(details, state)
            return
        }
        nativeStart(applicationId)
        nativeUpdatePresence(details, state)
        started = true
        stopping = false
        mainHandler.removeCallbacks(callbackPump)
        mainHandler.post(callbackPump)
    }

    fun showReader(title: String, chapter: String?) {
        val normalizedTitle = title.trim().ifBlank { "manga" }
        details = "Reading $normalizedTitle"
        state = chapter?.trim().orEmpty().ifBlank { "Opening chapter" }
        if (started) {
            nativeUpdatePresence(details, state)
        }
    }

    fun showBrowsing() {
        details = "Browsing Flowborn"
        state = ""
        if (started) {
            nativeUpdatePresence(details, state)
        }
    }

    fun stop() {
        if (!started) return
        started = false
        mainHandler.removeCallbacks(callbackPump)
        nativeClearPresence()
        nativeStop()
        stopping = !nativeIsDisconnected()
        if (stopping) {
            mainHandler.post(callbackPump)
        }
        Log.i("FlowbornDiscord", "Rich Presence disabled")
    }

    private external fun nativeStart(applicationId: Long)
    private external fun nativeUpdatePresence(details: String, state: String)
    private external fun nativeClearPresence()
    private external fun nativeRunCallbacks()
    private external fun nativeIsDisconnected(): Boolean
    private external fun nativeStop()

    @Suppress("DEPRECATION")
    private fun isDiscordInstalled(activity: Activity): Boolean =
        try {
            activity.packageManager.getPackageInfo("com.discord", 0)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
}
