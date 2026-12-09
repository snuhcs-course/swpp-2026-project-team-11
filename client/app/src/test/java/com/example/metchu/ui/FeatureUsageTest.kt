package com.example.metchu.ui

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import com.example.metchu.FakeApi
import com.example.metchu.FakeAuthApi
import com.example.metchu.FakeRoomApi
import com.example.metchu.MemoryRoomStore
import com.example.metchu.FakeTelemetry
import com.example.metchu.Fixtures
import com.example.metchu.MemoryAccountStore
import com.example.metchu.R
import com.example.metchu.data.model.AnswerId
import com.example.metchu.data.model.Engine
import com.example.metchu.data.network.EventRequest
import com.example.metchu.data.repository.AuthRepository
import com.example.metchu.data.repository.RecommendRepository
import com.example.metchu.data.repository.RoomRepository
import com.example.metchu.ui.account.AccountViewModel
import com.example.metchu.ui.account.SavedList
import com.example.metchu.ui.group.GroupViewModel
import com.example.metchu.ui.main.RecommendViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import com.google.gson.stream.MalformedJsonException
import java.io.IOException

/** Feature usage for the telemetry: each action the user takes counts once, a retry does not. */
@OptIn(ExperimentalCoroutinesApi::class)
class FeatureUsageTest {

    @get:Rule
    val instantTasks = InstantTaskExecutorRule()

    private val scheduler = TestCoroutineScheduler()
    private val telemetry = FakeTelemetry()

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher(scheduler))
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun aSoloSessionCountsEachActionWithItsChoices() {
        val api = FakeApi()
        val viewModel = RecommendViewModel(RecommendRepository(api), telemetry)
        val question = Fixtures.state("question")
        val guess = Fixtures.state("guess_food")
        api.reply(question)
        viewModel.start("LU", Engine.RL, areas = listOf("snu_station", "campus"), priceLevels = listOf(2, 1), token = "t")
        api.reply(guess)
        viewModel.answer(AnswerId.YES, question.step)
        api.reply(guess)
        viewModel.feedback(accepted = false)
        api.reply(question)
        viewModel.undo()
        api.reply(guess)
        viewModel.recommendNow()
        viewModel.menu("학생회관식당")
        viewModel.track(EventRequest.BOOKMARK, "학생회관식당")
        viewModel.track(EventRequest.BACKGROUND)
        viewModel.startOver()
        viewModel.resume()
        assertEquals(
            listOf(
                "solo_start areas=campus,snu_station engine=rl meal=LU prices=1,2 signed_in=true",
                "solo_answer answer=yes answered=${question.step.questionCount}",
                "solo_find_another",
                "solo_undo",
                "solo_recommend_now answered=${question.step.questionCount}",
                "bookmark_add",
                "solo_home step=guess",
                "solo_resume"
            ),
            telemetry.features.toList()
        )
    }

    @Test
    fun aRetryIsNotAnotherUseAndAnUnusableReplyIsAnError() {
        val api = FakeApi()
        val viewModel = RecommendViewModel(RecommendRepository(api), telemetry)
        val question = Fixtures.state("question")
        api.fail(IOException("offline"))
        viewModel.start("LU")
        api.reply(question)
        viewModel.retry()
        assertEquals(listOf("solo_start"), telemetry.names)
        api.fail(IllegalStateException("not the reply this app expects"))
        viewModel.answer(AnswerId.NO, question.step)
        assertEquals(1, telemetry.errors.size)
    }

    @Test
    fun aReplyCutShortIsAServerErrorReportedAndNoServerIsNot() {
        val api = FakeApi()
        val viewModel = RecommendViewModel(RecommendRepository(api), telemetry)
        api.fail(MalformedJsonException("Unterminated object"))
        viewModel.start("LU")
        assertEquals(R.string.error_server, viewModel.error.value?.message)
        assertEquals(1, telemetry.errors.size)
        api.fail(IOException("offline"))
        viewModel.retry()
        assertEquals(R.string.error_no_server, viewModel.error.value?.message)
        assertEquals(1, telemetry.errors.size)
    }

    @Test
    fun aRoomCountsEachMembersActions() {
        val api = FakeRoomApi()
        val viewModel = GroupViewModel(RoomRepository(api), MemoryRoomStore(), telemetry)
        val created = Fixtures.roomReply("room_created")
        val asking = Fixtures.room("room_asking")
        api.reply(created)
        viewModel.create(null, "지민", emptyList(), "ko", "LU", listOf("campus"), roundSeconds = 30)
        api.reply(Fixtures.room("room_lobby"))
        viewModel.addBot()  // a test bot is not a feature use
        api.reply(asking)
        viewModel.start()
        api.reply(asking)
        viewModel.answer(AnswerId.PROBABLY_YES)
        api.reply(asking)
        viewModel.recommendNow()
        api.reply(asking)
        viewModel.another()
        api.reply(asking)
        viewModel.vote(0, agree = true)
        api.reply(asking)
        viewModel.decide(0)
        viewModel.leave()
        assertEquals(
            listOf(
                "room_create round_seconds=30 signed_in=false",
                "room_start",
                "room_answer answer=probably_yes",
                "room_recommend_now",
                "room_find_another",
                "room_vote agree=true",
                "room_decide",
                "room_leave status=${asking.status}"
            ),
            telemetry.features.toList()
        )
    }

    @Test
    fun aRoomWithTestBotsCountsNothingOnceTheServerSaysSo() {
        val api = FakeRoomApi()
        val viewModel = GroupViewModel(RoomRepository(api), MemoryRoomStore(), telemetry)
        val asking = Fixtures.room("room_asking").copy(bots = 1)
        api.reply(Fixtures.roomReply("room_created"))
        viewModel.create(null, "지민", emptyList(), "ko", "LU", listOf("campus"))
        api.reply(Fixtures.room("room_lobby").copy(bots = 1))
        viewModel.addBot()
        api.reply(asking)
        viewModel.start()
        api.reply(asking)
        viewModel.answer(AnswerId.YES)
        api.reply(asking)
        viewModel.decide(0)
        viewModel.leave()
        assertEquals(listOf("room_create round_seconds=15 signed_in=false"), telemetry.features.toList())
    }

    @Test
    fun joiningCountsOnceAndAFailedJoinRetriedDoesNotCountAgain() {
        val api = FakeRoomApi()
        val viewModel = GroupViewModel(RoomRepository(api), MemoryRoomStore(), telemetry)
        api.fail(IOException("offline"))
        viewModel.join(null, "0427", "서연", emptyList(), "ko")
        api.reply(Fixtures.roomReply("room_created"))
        viewModel.retry()
        assertEquals(listOf("room_join signed_in=false"), telemetry.features.toList())
        viewModel.leave()
    }

    @Test
    fun signingInAndOutAndClearingAListCount() {
        val api = FakeAuthApi()
        val viewModel = AccountViewModel(AuthRepository(MemoryAccountStore(), api), telemetry)
        viewModel.logIn(" ", "")
        assertTrue("an empty form is not a use", telemetry.features.isEmpty())
        api.fail(IOException("offline"))
        viewModel.logIn("metchu_user", "a-long-password-1")
        api.fail(IOException("offline"))
        viewModel.signUp("metchu_user", "a-long-password-1", "a-long-password-1")
        viewModel.logOut()
        viewModel.clear(SavedList.HISTORY)
        viewModel.google { null }
        assertEquals(listOf("account_log_in", "account_sign_up", "account_log_out"), telemetry.features.toList())
    }
}
