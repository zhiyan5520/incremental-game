package com.example.incremental.data

import android.content.Context
import android.content.SharedPreferences

class SharedPreferencesSaveStore(context: Context) : SaveStore {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun load(): String? = prefs.getString(KEY_SAVE, null)

    override fun save(raw: String) {
        prefs.edit().putString(KEY_SAVE, raw).apply()
    }

    private companion object {
        const val PREFS_NAME = "incremental_game_prefs"
        const val KEY_SAVE = "game_save_v2"
    }
}
