package com.ntrwxqzk.bumperboatlagoon

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.webkit.WebView
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.ntrwxqzk.bumperboatlagoon.data.secureAddress
import com.ntrwxqzk.bumperboatlagoon.ui.hideSystemBars
import com.ntrwxqzk.bumperboatlagoon.ui.theme.BumperCityTheme
import com.ntrwxqzk.bumperboatlagoon.ui.useWhiteSystemBars

class ReadingActivity : ComponentActivity() {
    private var address by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val initialAddress = intent.readAddress()
        if (initialAddress == null) {
            finish()
            return
        }
        address = initialAddress

        useWhiteSystemBars(allowAllCutouts = true)
        window.hideSystemBars()
        setContent {
            BumperCityTheme {
                address?.let { page ->
                    key(page) {
                        val needsCompatibility = remember { needsCompatibilityReader(page) }
                        if (needsCompatibility) LegacyReadingPane(page) else ReadingPane(page)
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val newAddress = intent.readAddress() ?: return
        setIntent(intent)
        address = newAddress
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) window.hideSystemBars()
    }

    companion object {
        private const val EXTRA_ADDRESS = "page_address"

        internal fun createIntent(context: Context, address: String): Intent =
            Intent(context, ReadingActivity::class.java)
                .putExtra(EXTRA_ADDRESS, address)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)

        private fun Intent.readAddress(): String? =
            getStringExtra(EXTRA_ADDRESS)?.let(::secureAddress)
    }
}

private fun needsCompatibilityReader(address: String): Boolean {
    val host = Uri.parse(address).host ?: return false
    if (host != "winline.ru" && !host.endsWith(".winline.ru")) return false

    // The registration page uses dynamic viewport units, supported from Chromium 108.
    val version = WebView.getCurrentWebViewPackage()?.versionName?.substringBefore('.')?.toIntOrNull()
    return version == null || version < 108
}
