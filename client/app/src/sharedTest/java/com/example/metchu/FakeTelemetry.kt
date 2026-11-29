package com.example.metchu

import com.example.metchu.data.telemetry.Telemetry
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Keeps what the app reports: [features] as "name" or "name key=value ..." (keys sorted), each
 * finished request in [requests] as "METHOD url code requestBytes responseBytes", and [errors].
 */
class FakeTelemetry : Telemetry {
    val features = CopyOnWriteArrayList<String>()
    val requests = CopyOnWriteArrayList<String>()
    val errors = CopyOnWriteArrayList<Throwable>()

    override fun feature(name: String, params: Map<String, String>) {
        features += (listOf(name) + params.toSortedMap().map { (key, value) -> "$key=$value" }).joinToString(" ")
    }

    override fun request(method: String, url: String) = Telemetry.Request { code, requestBytes, responseBytes ->
        requests += "$method $url $code $requestBytes $responseBytes"
    }

    override fun error(error: Throwable) {
        errors += error
    }

    /** Just the names of [features]. */
    val names: List<String> get() = features.map { it.substringBefore(' ') }
}
