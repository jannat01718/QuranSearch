package com.islamic.sangi.logic

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.islamic.sangi.R
import java.io.IOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

/** A server answered with a non-2xx status. */
class HttpFailure(val code: Int) : IOException("http $code")

/** Overpass answered 200 but with a "remark" (it was busy or ran out of time): the list in that answer cannot be trusted. */
class OverpassRemark(remark: String) : IOException("overpass: $remark")

/** True when Android itself says there is no usable network (airplane mode, Wi-Fi without data, per-app block shows as no network too). */
fun hasNetwork(context: Context): Boolean = try {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val caps = cm.getNetworkCapabilities(cm.activeNetwork)
    caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
} catch (e: Exception) {
    true // cannot tell: do not claim "offline"
}

/** One short Bengali sentence saying why a request failed (not the raw exception text). */
fun describeNetError(context: Context, e: Throwable?): String {
    if (!hasNetwork(context)) return AppLang.s(R.string.err_offline)
    return when {
        e is HttpFailure && e.code == 429 -> AppLang.s(R.string.err_busy)
        e is HttpFailure && e.code == 403 -> AppLang.s(R.string.err_blocked)
        e is HttpFailure && e.code in 500..599 -> AppLang.s(R.string.err_server)
        e is HttpFailure -> AppLang.s(R.string.err_http, e.code)
        e is OverpassRemark -> AppLang.s(R.string.err_server)
        e is UnknownHostException -> AppLang.s(R.string.err_dns)
        e is SocketTimeoutException -> AppLang.s(R.string.err_timeout)
        e is ConnectException || e is NoRouteToHostException -> AppLang.s(R.string.err_connect)
        e is SSLException -> AppLang.s(R.string.err_ssl)
        e is org.json.JSONException -> AppLang.s(R.string.err_reply)
        else -> AppLang.s(R.string.err_other)
    }
}
