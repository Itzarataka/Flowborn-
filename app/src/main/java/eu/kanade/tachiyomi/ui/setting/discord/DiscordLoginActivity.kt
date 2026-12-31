package eu.kanade.tachiyomi.ui.setting.discord

import android.net.Uri
import android.widget.Toast
import androidx.lifecycle.lifecycleScope
import eu.kanade.tachiyomi.ui.setting.track.BaseOAuthLoginActivity
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.launch
import mihon.app.di.appGraph
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR

class DiscordLoginActivity : BaseOAuthLoginActivity() {

    override fun handleResult(uri: Uri) {
        lifecycleScope.launch {
            val result = appGraph.discordAuthManager.completeAuthorization(uri)
            result.onSuccess { account ->
                toast(stringResource(MR.strings.discord_login_success, account.label))
            }.onFailure { error ->
                val message = error.message?.takeIf { it.isNotBlank() }
                    ?: stringResource(MR.strings.unknown_error)
                toast(
                    stringResource(MR.strings.discord_login_failed, message),
                    Toast.LENGTH_LONG,
                )
            }
            returnToSettings()
        }
    }
}
