package com.example.metchu.data.telemetry

import android.content.Context
import android.os.Bundle
import android.os.SystemClock
import com.google.firebase.FirebaseApp
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.google.firebase.perf.FirebasePerformance

/**
 * [Telemetry] through Firebase: features are Analytics events and lines in the Crashlytics log,
 * requests are Performance Monitoring network traces (one that got no reply is the Analytics
 * event [REQUEST_FAILED] instead), and errors are Crashlytics non-fatal reports. Crashlytics
 * catches crashes, and ANRs on Android 11 and later, by itself.
 */
class FirebaseTelemetry private constructor(context: Context) : Telemetry {
    private val analytics = FirebaseAnalytics.getInstance(context)
    private val crashlytics = FirebaseCrashlytics.getInstance()
    private val performance = FirebasePerformance.getInstance()

    override fun feature(name: String, params: Map<String, String>) {
        analytics.logEvent(name, Bundle().apply { params.forEach { (key, value) -> putString(key, value.take(MAX_VALUE)) } })
        crashlytics.log(if (params.isEmpty()) name else "$name $params")
    }

    override fun request(method: String, url: String): Telemetry.Request {
        val metric = performance.newHttpMetric(url, method)
        val started = SystemClock.elapsedRealtime()
        metric.start()
        return Telemetry.Request { code, requestBytes, responseBytes ->
            if (code == null) {
                // Performance drops a trace without a response code, so a request that got no reply
                // (a timeout, no network) is an Analytics event instead, with how long it waited.
                val waited = SystemClock.elapsedRealtime() - started
                val path = "/" + url.substringAfter("://").substringAfter('/', "")
                analytics.logEvent(REQUEST_FAILED, Bundle().apply {
                    putString("method", method)
                    putString("path", path.take(MAX_VALUE))
                    putLong("waited_ms", waited)
                })
                crashlytics.log("$REQUEST_FAILED $method $path after $waited ms")
                return@Request
            }
            metric.setHttpResponseCode(code)
            // An unknown size is left out rather than counted as 0.
            if (requestBytes >= 0) metric.setRequestPayloadSize(requestBytes)
            if (responseBytes >= 0) metric.setResponsePayloadSize(responseBytes)
            metric.stop()
        }
    }

    override fun error(error: Throwable) = crashlytics.recordException(ReportedError(error))

    companion object {
        /** Analytics keeps at most 100 characters of a parameter's value. */
        private const val MAX_VALUE = 100

        /** The Analytics event of a request that got no reply. */
        const val REQUEST_FAILED = "request_failed"

        /**
         * Firebase when this build has the project's google-services.json (Firebase started with
         * the app), else null: a build without it reports nothing.
         */
        fun from(context: Context): Telemetry? =
            if (FirebaseApp.getApps(context).isEmpty()) null else FirebaseTelemetry(context.applicationContext)
    }
}
