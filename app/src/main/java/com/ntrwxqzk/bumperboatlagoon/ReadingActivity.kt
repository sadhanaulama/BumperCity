package com.ntrwxqzk.bumperboatlagoon

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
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

        useWhiteSystemBars()
        window.hideSystemBars()
        setContent {
            BumperCityTheme {
                address?.let { page ->
                    key(page) { ReadingPane(page) }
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
