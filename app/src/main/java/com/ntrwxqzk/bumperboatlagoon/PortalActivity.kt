package com.ntrwxqzk.bumperboatlagoon

import android.content.ActivityNotFoundException
import android.net.Uri
import android.os.Bundle
import android.webkit.CookieManager
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebView as BrowserPane
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import com.ntrwxqzk.bumperboatlagoon.ui.hideSystemBars
import com.ntrwxqzk.bumperboatlagoon.ui.theme.BumperCityTheme

class PortalActivity : ComponentActivity() {
    private var fileSelection: ValueCallback<Array<Uri>>? = null
    private val pickFiles = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val callback = fileSelection
        fileSelection = null
        callback?.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data))
    }
    private val chrome = object : WebChromeClient() {
        override fun onShowFileChooser(
            view: BrowserPane,
            callback: ValueCallback<Array<Uri>>,
            params: FileChooserParams,
        ): Boolean {
            fileSelection?.onReceiveValue(null)
            fileSelection = callback
            try {
                pickFiles.launch(params.createIntent())
            } catch (_: ActivityNotFoundException) {
                fileSelection = null
                callback.onReceiveValue(null)
            }
            return true
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val address = intent.getStringExtra(ADDRESS)
        if (address == null || !isSecureAddress(address)) {
            finish()
            return
        }
        enableEdgeToEdge()
        window.hideSystemBars()
        setContent { BumperCityTheme { SitePane(address, chrome = chrome) } }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) window.hideSystemBars()
    }

    override fun onPause() {
        super.onPause()
        CookieManager.getInstance().flush()
    }

    override fun onDestroy() {
        fileSelection?.onReceiveValue(null)
        fileSelection = null
        super.onDestroy()
    }

    companion object {
        internal const val ADDRESS = "entry_address"
    }
}
