package com.example.metchu.data

import com.example.metchu.FakeTelemetry
import com.example.metchu.data.telemetry.ReportedError
import com.example.metchu.data.telemetry.TimingInterceptor
import com.example.metchu.data.telemetry.isUnreadableReply
import com.google.gson.stream.MalformedJsonException
import com.example.metchu.data.telemetry.metricUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import java.io.EOFException
import java.io.IOException
import java.util.concurrent.TimeUnit

/** The response times: what each request reports, and the URL it is reported under. */
class TimingTest {

    private val server = MockWebServer()
    private val telemetry = FakeTelemetry()
    private lateinit var client: OkHttpClient

    @Before
    fun setUp() {
        server.start()
        client = OkHttpClient.Builder().addInterceptor(TimingInterceptor { telemetry }).build()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun idsAndCodesBecomePlaceholdersAndTheQueryIsLeftOut() {
        val session = "208b8e1a285c4a779ff7b1e06a7ec78b"
        assertEquals("https://example.org/api/sessions/:id/answer/",
            metricUrl("https://example.org/api/sessions/$session/answer/".toHttpUrl()))
        assertEquals("https://example.org/api/sessions/:id/menu/",
            metricUrl("https://example.org/api/sessions/$session/menu/?restaurant=%ED%95%99".toHttpUrl()))
        assertEquals("https://example.org/api/rooms/:code/vote/", metricUrl("https://example.org/api/rooms/0427/vote/".toHttpUrl()))
        assertEquals("https://example.org/api/auth/bookmarks/:n/", metricUrl("https://example.org/api/auth/bookmarks/1234/".toHttpUrl()))
        assertEquals("http://10.0.2.2:8000/api/sessions/", metricUrl("http://10.0.2.2:8000/api/sessions/".toHttpUrl()))
    }

    @Test
    fun aReplyReportsItsCodeAndSizes() {
        server.enqueue(MockResponse().setResponseCode(201).setBody("12345"))
        val body = """{"meal":"LU"}""".toRequestBody("application/json".toMediaType())
        client.newCall(Request.Builder().url(server.url("/api/sessions/")).post(body).build()).execute().close()
        assertEquals(listOf("POST ${server.url("/api/sessions/")} 201 13 5"), telemetry.requests)
    }

    @Test
    fun aRequestWithNoReplyReportsNoCodeAndStillFails() {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))
        try {
            client.newCall(Request.Builder().url(server.url("/api/health/")).build()).execute()
            fail("expected IOException")
        } catch (_: IOException) {
        }
        assertEquals(1, telemetry.requests.size)
        assertTrue(telemetry.requests.single(), telemetry.requests.single().endsWith(" null 0 -1"))
    }

    @Test
    fun aRequestTheAppCancelsIsNotReported() {
        server.enqueue(MockResponse().setHeadersDelay(5, TimeUnit.SECONDS))
        val call = client.newCall(Request.Builder().url(server.url("/api/rooms/0427/")).build())
        Thread { Thread.sleep(200); call.cancel() }.start()
        try {
            call.execute()
            fail("expected IOException")
        } catch (_: IOException) {
        }
        assertEquals(emptyList<String>(), telemetry.requests.toList())
    }

    @Test
    fun aReportedErrorKeepsTheTypesAndStackButNoMessage() {
        val sentinel = "sentinel-reply-value-4711"
        val original = IllegalStateException("bad food_id", NumberFormatException("For input string: \"$sentinel\""))
        val reported = ReportedError(original)
        assertEquals("java.lang.IllegalStateException <- java.lang.NumberFormatException", reported.message)
        assertEquals(null, reported.cause)
        assertEquals(original.stackTrace.toList(), reported.stackTrace.toList())
        assertFalse(reported.toString().contains(sentinel))
        assertFalse(reported.stackTraceToString().contains(sentinel))
    }

    @Test
    fun onlyAReplyThatCannotBeReadIsUnreadable() {
        assertTrue(MalformedJsonException("x").isUnreadableReply())
        assertTrue(EOFException().isUnreadableReply())
        assertFalse(IOException("offline").isUnreadableReply())
    }
}
