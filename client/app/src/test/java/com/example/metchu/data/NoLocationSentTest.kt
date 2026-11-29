package com.example.metchu.data

import com.example.metchu.Fixtures
import com.example.metchu.data.model.Allergen
import com.example.metchu.data.network.EventRequest
import com.example.metchu.data.network.RetrofitInstance
import com.example.metchu.data.repository.RecommendRepository
import com.example.metchu.data.repository.RoomRepository
import com.google.gson.JsonElement
import com.google.gson.JsonParser
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * The map shows the phone's location, but it stays on the phone: every request that opens a
 * session or a room, prepares one or reports what the user did in it is sent with every field
 * it has and carries no position.
 */
class NoLocationSentTest {

    private val server = MockWebServer()

    @Before
    fun setUp() = server.start()

    @After
    fun tearDown() = server.shutdown()

    private fun reply(fixture: String, code: Int = 200) = server.enqueue(MockResponse().setResponseCode(code).setBody(Fixtures.json(fixture)))

    private fun keys(element: JsonElement): List<String> = when {
        element.isJsonObject -> element.asJsonObject.entrySet().flatMap { (key, value) -> listOf(key) + keys(value) }
        element.isJsonArray -> element.asJsonArray.flatMap(::keys)
        else -> emptyList()
    }

    @Test
    fun sessionRoomPrewarmAndEventBodiesCarryNoPosition() = runTest {
        val sessions = RecommendRepository(RetrofitInstance.create(server.url("/").toString()))
        val rooms = RoomRepository(RetrofitInstance.createRooms(server.url("/").toString()))
        reply("question", 201)
        sessions.createSession("LU", "rl", listOf(Allergen.EGG), "ko", listOf("campus"), listOf(1, 2), token = "t")
        server.enqueue(MockResponse().setResponseCode(204))
        sessions.prewarm("LU", listOf(Allergen.EGG), listOf("campus"))
        reply("room_created", 201)
        rooms.create(null, "민지", listOf(Allergen.EGG), "ko", "LU", listOf("campus"), listOf(1))
        reply("room_created", 201)
        rooms.join(null, "1234", "서연", listOf(Allergen.EGG), "ko")
        server.enqueue(MockResponse().setResponseCode(204))
        sessions.event("s1", EventRequest.DIRECTIONS, "학생회관식당")

        val paths = mutableListOf<String>()
        repeat(5) {
            val request = server.takeRequest()
            paths += request.path!!
            val sent = keys(JsonParser().parse(request.body.readUtf8()))
            assertTrue("${request.path} sent $sent", sent.none { it in PositionKeys })
        }
        assertEquals(listOf("/api/sessions/", "/api/sessions/prewarm/", "/api/rooms/", "/api/rooms/join/", "/api/sessions/s1/event/"), paths)
    }

    private companion object {
        val PositionKeys = setOf("lat", "lng", "latitude", "longitude", "location", "position")
    }
}
