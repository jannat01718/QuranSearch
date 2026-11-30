package com.islamic.sangi.logic

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.telephony.TelephonyManager
import androidx.annotation.ArrayRes
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import java.util.Locale
import java.util.TimeZone

/**
 * The app language: "bn" (Bengali) or "en" (English).
 *
 * - The choice is kept in a small SharedPreferences file (read synchronously, because it is needed in
 *   `attachBaseContext`, before DataStore / Compose exist). Nothing saved = decided by country at every app start
 *   ([DefaultLang]): in Bangladesh -> "bn", elsewhere -> "en". Once chosen in Settings, the choice always wins.
 * - Screens read texts with `stringResource` (the Activity context is wrapped with [wrap]).
 * - Code without a Context (view models, formatters, notifications) reads texts with [s] / [arr].
 * - [change] saves the new language and starts a fresh Activity, so every ViewModel is built again in the new language.
 */
object AppLang {
    const val BN = "bn"
    const val EN = "en"
    const val EXTRA_ROUTE = "start_route"

    private const val PREFS = "app_lang"
    private const val KEY = "code"

    @Volatile var code: String = EN
        private set

    val isBn: Boolean get() = code == BN

    /** Localized application context used by [s] and [arr]. */
    @Volatile private var localized: Context? = null

    private fun readSaved(base: Context): String {
        val saved = try {
            base.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
        } catch (e: Exception) {
            null
        }
        if (saved == BN || saved == EN) return saved
        return countryDefault(base)
    }

    private fun countryDefault(base: Context): String {
        val phone = try {
            base.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
        } catch (e: Exception) {
            null
        }
        fun read(f: (TelephonyManager) -> String?): String? = try { phone?.let(f) } catch (e: Exception) { null }
        return if (DefaultLang.isBangladesh(read { it.networkCountryIso }, read { it.simCountryIso }, TimeZone.getDefault().id)) BN else EN
    }

    /** Call from `Application.attachBaseContext`: reads the saved language and returns the wrapped context. */
    fun load(base: Context): Context {
        code = readSaved(base)
        return wrap(base)
    }

    /** Call from `Application.onCreate`: from now on [s] / [arr] work. */
    fun attach(app: Context) {
        localized = wrap(app)
    }

    /** A context whose resources use the app language (Activity.attachBaseContext, services, receivers). */
    fun wrap(base: Context): Context {
        val loc = Locale.forLanguageTag(code)
        val cfg = Configuration(base.resources.configuration)
        cfg.setLocale(loc)
        cfg.setLayoutDirection(loc)
        return base.createConfigurationContext(cfg)
    }

    /** Text from strings.xml for code without a Context. Needs [attach] (done in the Application). */
    fun s(@StringRes id: Int, vararg args: Any): String {
        val c = localized ?: return ""
        return if (args.isEmpty()) c.getString(id) else c.getString(id, *args)
    }

    /** Plural text ([n] picks the form; [args] fill the placeholders, usually the formatted number). */
    fun p(@PluralsRes id: Int, n: Int, vararg args: Any): String =
        localized?.resources?.getQuantityString(id, n, *args).orEmpty()

    fun arr(@ArrayRes id: Int): List<String> = localized?.resources?.getStringArray(id)?.toList().orEmpty()

    /**
     * Saves the language and restarts the app screen in it. [route] is where the new Activity opens
     * (null = Home). A new Activity (not `recreate()`) so that no ViewModel keeps old-language text.
     */
    fun change(activity: Activity, newCode: String, route: String? = null) {
        if (newCode != BN && newCode != EN) return
        if (newCode == code) return
        val app = activity.applicationContext
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, newCode).apply()
        code = newCode
        localized = wrap(app)
        val next = Intent(activity, activity.javaClass).apply {
            if (route != null) putExtra(EXTRA_ROUTE, route)
        }
        activity.finish()
        activity.startActivity(next)
        @Suppress("DEPRECATION")
        activity.overridePendingTransition(0, 0)
    }
}
