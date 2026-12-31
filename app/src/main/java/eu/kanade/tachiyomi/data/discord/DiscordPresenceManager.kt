package eu.kanade.tachiyomi.data.discord

import android.app.Activity
import android.content.pm.PackageManager
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.Process
import android.util.Log
import com.discord.socialsdk.DiscordSocialSdkInit
import eu.kanade.tachiyomi.BuildConfig

object DiscordPresenceManager {
    private const val CALLBACK_INTERVAL_MS = 500L
    private const val LOG_TAG = "FlowbornDiscord"

    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var started = false

    @Volatile
    private var nativeLoaded = false

    private var workerThread: HandlerThread? = null
    private var worker: Handler? = null
    private var pumpRunning = false
    private var desiredPresence = DiscordPresenceFormatter.browsing()
    private var lastQueuedPresence: DiscordPresenceContent? = null

    private val callbackPump = object : Runnable {
        override fun run() {
            if (!nativeLoaded) {
                pumpRunning = false
                return
            }
            nativeRunCallbacks()
            if (started || !nativeIsDisconnected()) {
                worker?.postDelayed(this, CALLBACK_INTERVAL_MS)
            } else {
                pumpRunning = false
            }
        }
    }

    fun setEnabled(activity: Activity, enabled: Boolean) {
        if (enabled) start(activity) else stop()
    }

    fun start(activity: Activity) {
        if (!isDiscordInstalled(activity)) {
            Log.i(LOG_TAG, "Rich Presence unavailable: Discord is not installed")
            return
        }

        val applicationId = BuildConfig.DISCORD_CLIENT_ID.toLongOrNull()
        if (applicationId == null || applicationId <= 0) {
            Log.w(LOG_TAG, "Rich Presence disabled: Discord application ID is invalid")
            return
        }

        try {
            DiscordSocialSdkInit.setEngineActivity(activity)
        } catch (t: Throwable) {
            Log.e(LOG_TAG, "Failed to initialize Discord SDK", t)
            return
        }

        if (started) return

        started = true
        lastQueuedPresence = null
        val handler = ensureWorker()
        handler.post {
            if (!nativeLoaded) {
                try {
                    System.loadLibrary("flowborn_discord")
                    nativeLoaded = true
                } catch (t: Throwable) {
                    Log.e(LOG_TAG, "Failed to load Discord Rich Presence library", t)
                    mainHandler.post {
                        started = false
                        lastQueuedPresence = null
                    }
                    return@post
                }
            }

            nativeStart(applicationId)
            if (!pumpRunning) {
                pumpRunning = true
                handler.postDelayed(callbackPump, CALLBACK_INTERVAL_MS)
            }
        }
        updateNativePresence(desiredPresence, force = true)
        Log.i(LOG_TAG, "Rich Presence enabled")
    }

    fun showReader(title: String?, chapterName: String?, chapterNumber: String? = null) {
        updatePresence(
            DiscordPresenceFormatter.reading(
                title = title,
                chapterName = chapterName,
                chapterNumber = chapterNumber,
            ),
        )
    }

    fun showBrowsing() {
        updatePresence(DiscordPresenceFormatter.browsing())
    }

    private fun updatePresence(presence: DiscordPresenceContent) {
        desiredPresence = presence
        if (!started) return
        updateNativePresence(presence, force = false)
    }

    private fun updateNativePresence(presence: DiscordPresenceContent, force: Boolean) {
        if (!force && presence == lastQueuedPresence) return
        lastQueuedPresence = presence
        val handler = worker ?: return
        handler.post {
            if (!nativeLoaded) return@post
            nativeUpdatePresence(presence.details, presence.state.orEmpty())
        }
    }

    fun stop() {
        if (!started) return

        started = false
        lastQueuedPresence = null
        worker?.post {
            if (!nativeLoaded) return@post
            nativeStop()
            if (!pumpRunning) {
                pumpRunning = true
                worker?.post(callbackPump)
            }
        }
        Log.i(LOG_TAG, "Rich Presence disabled")
    }

    private fun ensureWorker(): Handler {
        worker?.let { return it }
        val thread = HandlerThread("FlowbornDiscord", Process.THREAD_PRIORITY_BACKGROUND).apply {
            start()
        }
        val handler = Handler(thread.looper)
        workerThread = thread
        worker = handler
        return handler
    }

    private external fun nativeStart(applicationId: Long)
    private external fun nativeUpdatePresence(details: String, state: String)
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
