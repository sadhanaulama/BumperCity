package com.ntrwxqzk.bumperboatlagoon.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.JSONArray
import org.json.JSONException

internal class PageLanguage(
    context: Context,
    private val entry: String,
    private val storage: SharedPreferences = context.getSharedPreferences("start_page", Context.MODE_PRIVATE),
) {
    private val start = entry.toHttpUrlOrNull()

    fun restoreAddress(): String {
        val saved = storage.all
        if (saved["language_entry"] != entry) return entry
        val path = saved["language_path"] as? String ?: return entry
        if (!path.startsWith('/')) return entry
        return start?.newBuilder()?.encodedPath(path)?.build()?.toString() ?: entry
    }

    fun saveAddress(currentAddress: String, links: String) {
        val original = start ?: return
        val current = secureAddress(currentAddress)?.toHttpUrlOrNull() ?: return
        if (!original.isSameOrigin(current)) return

        val alternatives = try {
            JSONArray(links)
        } catch (_: JSONException) {
            return
        }
        val originalLanguages = mutableSetOf<String>()
        val currentLanguages = mutableSetOf<String>()
        for (index in 0 until alternatives.length()) {
            val link = alternatives.optJSONArray(index) ?: continue
            val language = link.optString(0).trim().lowercase()
            if (language.isEmpty() || language == "x-default") continue
            val alternate = secureAddress(link.optString(1))?.toHttpUrlOrNull() ?: continue
            if (!original.isSameOrigin(alternate)) continue
            if (alternate.encodedPath == original.encodedPath) originalLanguages.add(language)
            if (alternate.encodedPath == current.encodedPath) currentLanguages.add(language)
        }

        if (originalLanguages.isEmpty() || currentLanguages.isEmpty()) return
        if (original.encodedPath == current.encodedPath) {
            if (storage.getString("language_entry", null) == entry) {
                storage.edit {
                    remove("language_entry")
                    remove("language_path")
                }
            }
        } else if (originalLanguages.intersect(currentLanguages).isEmpty()) {
            // Keep the start parameters and fragment. Only a translated path changes.
            storage.edit {
                putString("language_entry", entry)
                putString("language_path", current.encodedPath)
            }
        }
    }
}

internal fun HttpUrl.isSameOrigin(other: HttpUrl): Boolean =
    scheme == other.scheme && host == other.host && port == other.port
