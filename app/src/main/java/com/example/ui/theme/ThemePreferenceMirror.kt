package com.example.ui.theme

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.StrictMode
import androidx.appcompat.app.AppCompatDelegate
import com.example.core.database.ThemeMode

/**
 * Tiny synchronous SharedPreferences mirror of the user's chosen [ThemeMode].
 *
 * DataStore remains the canonical preferences store in [com.example.core.database.CoreRepository],
 * while this lightweight synchronous mirror lets [com.example.VanijyaApp.onCreate] and
 * [com.example.MainActivity.onCreate] apply [AppCompatDelegate.setDefaultNightMode] and the exact
 * starting window/system-bar appearance BEFORE the first Compose frame draws — preventing any dark
 * flash on fresh installs even when the device is in system Dark Mode.
 *
 * Defaults to [ThemeMode.LIGHT] on fresh installs and after Reset App.
 */
object ThemePreferenceMirror {

    const val PREFS_NAME = "vanijya_theme_sync_prefs"
    private const val KEY_THEME_MODE = "theme_mode"

    fun read(context: Context): ThemeMode {
        val prevPolicy = StrictMode.allowThreadDiskReads()
        return try {
            val raw = context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_THEME_MODE, ThemeMode.LIGHT.name)
            runCatching { ThemeMode.valueOf(raw ?: ThemeMode.LIGHT.name) }
                .getOrDefault(ThemeMode.LIGHT)
        } catch (_: Exception) {
            ThemeMode.LIGHT
        } finally {
            StrictMode.setThreadPolicy(prevPolicy)
        }
    }

    fun write(context: Context, mode: ThemeMode) {
        val prevPolicy = StrictMode.allowThreadDiskWrites()
        try {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_THEME_MODE, mode.name)
                .commit()
        } catch (_: Exception) {
            // Non-fatal; DataStore holds canonical value.
        } finally {
            StrictMode.setThreadPolicy(prevPolicy)
        }
    }

    fun writeAndApply(context: Context, mode: ThemeMode) {
        write(context, mode)
        applyAppCompatNightMode(mode)
    }

    fun resetToLight(context: Context) {
        write(context, ThemeMode.LIGHT)
        applyAppCompatNightMode(ThemeMode.LIGHT)
    }

    fun nightModeFor(mode: ThemeMode): Int = when (mode) {
        ThemeMode.LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
        ThemeMode.DARK, ThemeMode.AMOLED -> AppCompatDelegate.MODE_NIGHT_YES
        ThemeMode.SYSTEM -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
    }

    fun applyAppCompatNightMode(mode: ThemeMode) {
        val target = nightModeFor(mode)
        if (Looper.myLooper() == Looper.getMainLooper()) {
            if (AppCompatDelegate.getDefaultNightMode() != target) {
                AppCompatDelegate.setDefaultNightMode(target)
            }
        } else {
            Handler(Looper.getMainLooper()).post {
                if (AppCompatDelegate.getDefaultNightMode() != target) {
                    AppCompatDelegate.setDefaultNightMode(target)
                }
            }
        }
    }

    fun isDarkEffective(mode: ThemeMode, systemDark: Boolean): Boolean = when (mode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.AMOLED -> true
        ThemeMode.SYSTEM -> systemDark
    }
}
