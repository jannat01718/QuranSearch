package com.islamic.sangi

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import com.islamic.sangi.logic.AlertHandler
import com.islamic.sangi.logic.AppLang
import com.islamic.sangi.ui.screens.QuranAudio
import com.islamic.sangi.logic.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class IslamicSangiApp : Application() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    // The saved app language is read before anything else, in every process start (Activity, service, alarm receiver).
    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(AppLang.load(base))
    }

    override fun onCreate() {
        super.onCreate()
        AppLang.attach(this)
        // restore the saved recitation state in every process start (service / notification buttons / network callback may come first)
        QuranAudio.attach(this)
        // HTML `window.addEventListener("online", ...)`: when the network comes back, retry a "Can't play" surah.
        try {
            val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            cm.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    QuranAudio.retryIfOnline()
                }
            })
        } catch (e: Exception) {
            // no connectivity service on this device/build: the retry button on the Audio page still works
        }
        // Whenever the saved prayer or alert settings change (and once at start): handle what is due now
        // (HTML ensure() + fireAlerts) and set the alarm for the next alert. Turning Adhan off cancels it.
        // The first run is the app starting (HTML: page load, `gap`): a "missed" notification is allowed then.
        // Later runs are settings changes while the app is open: no "missed" notification.
        val repo = SettingsRepository.get(this)
        // keeps a plain copy of the saved settings, so ViewModels start without a blocking read on the main thread
        scope.launch { repo.keepSnapshot() }
        scope.launch {
            var start = true
            repo.alarmState.collect { (s, a) ->
                try {
                    AlertHandler.process(this@IslamicSangiApp, s, a, allowMissed = start)
                } catch (e: Exception) {
                    android.util.Log.w("IslamicSangiApp", "alert processing failed", e)
                }
                start = false
            }
        }
    }
}
