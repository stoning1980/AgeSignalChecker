package com.baijiahu.test.age.signal

import android.app.Activity
import android.content.Context
import android.os.CancellationSignal
import android.os.SystemClock
import android.widget.Button
import android.widget.TextView
import androidx.core.os.OutcomeReceiverCompat
import androidx.credentials.agesignals.AgeSignalManager
import androidx.credentials.agesignals.GetAgeRangeRequest
import androidx.credentials.agesignals.GetAgeRangeResponse
import androidx.credentials.agesignals.exceptions.GetAgeRangeException
import androidx.credentials.agesignals.exceptions.GetAgeRangeInterruptedException
import androidx.credentials.agesignals.exceptions.GetAgeRangeProviderConfigurationException
import androidx.credentials.agesignals.exceptions.GetAgeRangeUnavailableException
import androidx.credentials.agesignals.exceptions.GetAgeRangeUnknownException
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.util.concurrent.Executor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AgeSignalsFlowTest {
    @Test
    fun launchDoesNotTriggerAgeRangeRequest() = withActivity { screen ->
        screen.recreate()
        screen.onActivity {
            assertTrue(it.findViewById<Button>(R.id.btnFetch).isEnabled)
            assertEquals("Not run", it.findViewById<TextView>(R.id.tvResults).text.toString())
            assertTrue(
                it.findViewById<TextView>(R.id.tvTitle).text.toString()
                    .contains(BuildConfig.AGE_SIGNALS_VERSION)
            )
        }
    }

    @Test
    fun boundedAndOpenEndedResponsesPassActivityContextAndPopulateState() = withActivity { screen ->
        var receivedContext: Context? = null
        var nextResponse = GetAgeRangeResponse(13, 17, GetAgeRangeResponse.ASSURANCE_TIER_B)
        val manager = fakeManager { context, executor, callback ->
            receivedContext = context
            executor.execute { callback.onResult(nextResponse) }
        }
        val model = MainViewModel(createManager = { manager }, clock = SystemClock::elapsedRealtime)

        var hostActivity: Activity? = null
        screen.onActivity {
            hostActivity = it
            model.getAgeRange(it)
        }
        await { model.uiState.value.result is CallResult.Success }
        assertSame(hostActivity, receivedContext)
        val bounded = (model.uiState.value.result as CallResult.Success).value
        assertEquals(AgeRangeData(13, 17, GetAgeRangeResponse.ASSURANCE_TIER_B), bounded)

        nextResponse = GetAgeRangeResponse(18, null, GetAgeRangeResponse.ASSURANCE_TIER_A)
        screen.onActivity { model.getAgeRange(it) }
        await { (model.uiState.value.result as? CallResult.Success)?.value?.lowerAgeBound == 18 }
        val openEnded = (model.uiState.value.result as CallResult.Success).value
        assertEquals(18, openEnded.lowerAgeBound)
        assertNull(openEnded.upperAgeBound)
        assertEquals(GetAgeRangeResponse.ASSURANCE_TIER_A, openEnded.assuranceTier)
    }

    @Test
    fun exceptionsMapToFailureStateWithoutCrash() = withActivity { screen ->
        val exceptions = listOf(
            GetAgeRangeProviderConfigurationException("Provider missing"),
            GetAgeRangeUnavailableException("Unavailable"),
            GetAgeRangeInterruptedException("Interrupted"),
            GetAgeRangeUnknownException("Unknown")
        )
        for (exception in exceptions) {
            val manager = fakeManager { _, executor, callback ->
                executor.execute { callback.onError(exception) }
            }
            val model = MainViewModel(createManager = { manager }, clock = SystemClock::elapsedRealtime)
            screen.onActivity { model.getAgeRange(it) }
            await { model.uiState.value.result is CallResult.Failure }
            val failure = model.uiState.value.result as CallResult.Failure
            assertEquals(exception.javaClass.simpleName, failure.exceptionType)
            assertEquals(exception.type, failure.errorType)
        }
    }

    @Test
    fun overlappingTapsDoNotStartAnotherCall() = withActivity { screen ->
        var started = 0
        var pendingCallback: OutcomeReceiverCompat<GetAgeRangeResponse, GetAgeRangeException>? = null
        var pendingExecutor: Executor? = null
        val manager = fakeManager { _, executor, callback ->
            started++
            pendingExecutor = executor
            pendingCallback = callback
        }
        val model = MainViewModel(createManager = { manager }, clock = SystemClock::elapsedRealtime)
        screen.onActivity {
            model.getAgeRange(it)
            model.getAgeRange(it)
            assertEquals(1, started)
            assertTrue(model.uiState.value.isLoading)
        }
        pendingExecutor!!.execute {
            pendingCallback!!.onResult(GetAgeRangeResponse(18, null, GetAgeRangeResponse.ASSURANCE_TIER_A))
        }
        await { model.uiState.value.result is CallResult.Success }
        assertFalse(model.uiState.value.isLoading)
    }

    private fun fakeManager(
        handler: (Context, Executor, OutcomeReceiverCompat<GetAgeRangeResponse, GetAgeRangeException>) -> Unit
    ): AgeSignalManager = object : AgeSignalManager {
        override fun getAgeRangeAsync(
            context: Context,
            request: GetAgeRangeRequest,
            cancellationSignal: CancellationSignal?,
            executor: Executor,
            callback: OutcomeReceiverCompat<GetAgeRangeResponse, GetAgeRangeException>
        ) {
            handler(context, executor, callback)
        }
    }

    private fun withActivity(test: (ActivityScenario<MainActivity>) -> Unit) {
        ActivityScenario.launch(MainActivity::class.java).use(test)
    }

    private fun await(condition: () -> Boolean) {
        val deadline = SystemClock.elapsedRealtime() + 5_000L
        while (SystemClock.elapsedRealtime() < deadline) {
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()
            if (condition()) return
            Thread.sleep(25)
        }
        assertTrue("SDK state did not settle", condition())
    }
}
