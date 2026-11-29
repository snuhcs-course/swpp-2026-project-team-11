package com.example.metchu.data.telemetry

import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.Response

/**
 * Times each request for [telemetry], the response time: from sending it to the reply's headers,
 * with the reply's code and both bodies' sizes (-1 when unknown). A request that gets no reply is
 * finished without a code and its exception goes on; one the app cancelled itself (a poll it no
 * longer needs, a room it left) is not reported. The URL is reported by [metricUrl].
 */
class TimingInterceptor(private val telemetry: () -> Telemetry = { AppTelemetry.current }) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val timed = telemetry().request(request.method, metricUrl(request.url))
        val sent = request.body?.contentLength() ?: 0
        val response = try {
            chain.proceed(request)
        } catch (e: Exception) {
            if (!chain.call().isCanceled()) timed.finish(null, sent, -1)
            throw e
        }
        timed.finish(response.code, sent, response.body?.contentLength() ?: -1)
        return response
    }
}

/**
 * [url] without its query, with a session ID, a room code and a bookmark ID in its path as :id,
 * :code and :n (characters a URL path keeps as they are), so requests of one kind add up together
 * and no ID leaves the phone.
 */
fun metricUrl(url: HttpUrl): String {
    val port = if (url.port == HttpUrl.defaultPort(url.scheme)) "" else ":${url.port}"
    val segments = url.pathSegments
    return "${url.scheme}://${url.host}$port/" + segments.indices.joinToString("/") { i ->
        val segment = segments[i]
        when {
            SESSION_ID.matches(segment) -> ":id"
            NUMBER.matches(segment) -> if (segments.getOrNull(i - 1) == "rooms") ":code" else ":n"
            else -> segment
        }
    }
}

private val SESSION_ID = Regex("[0-9a-f]{32}")
private val NUMBER = Regex("\\d+")
