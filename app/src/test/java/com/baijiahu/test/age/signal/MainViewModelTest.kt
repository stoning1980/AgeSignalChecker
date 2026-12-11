package com.baijiahu.test.age.signal

import androidx.credentials.agesignals.GetAgeRangeResponse
import androidx.credentials.agesignals.exceptions.GetAgeRangeInterruptedException
import androidx.credentials.agesignals.exceptions.GetAgeRangeProviderConfigurationException
import androidx.credentials.agesignals.exceptions.GetAgeRangeUnavailableException
import androidx.credentials.agesignals.exceptions.GetAgeRangeUnknownException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun initialStateIsIdleWithoutResult() {
        val viewModel = newViewModel()
        assertFalse(viewModel.uiState.value.isLoading)
        assertNull(viewModel.uiState.value.result)
    }

    @Test
    fun boundedAgeRangeSuccessStoresBoundsTierAndElapsedTime() = runTest(dispatcher) {
        var now = 100L
        val viewModel = newViewModel(clock = { now })

        viewModel.requestAgeRange {
            now = 142L
            GetAgeRangeResponse(13, 17, GetAgeRangeResponse.ASSURANCE_TIER_B)
        }
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        val success = state.result as CallResult.Success
        assertEquals(AgeRangeData(13, 17, GetAgeRangeResponse.ASSURANCE_TIER_B), success.value)
        assertEquals(42L, success.elapsedMs)
    }

    @Test
    fun openEndedAgeRangeSuccessPreservesNullUpperBound() = runTest(dispatcher) {
        val viewModel = newViewModel()

        viewModel.requestAgeRange {
            GetAgeRangeResponse(18, null, GetAgeRangeResponse.ASSURANCE_TIER_A)
        }
        advanceUntilIdle()

        val success = viewModel.uiState.value.result as CallResult.Success
        assertEquals(18, success.value.lowerAgeBound)
        assertNull(success.value.upperAgeBound)
        assertEquals(GetAgeRangeResponse.ASSURANCE_TIER_A, success.value.assuranceTier)
    }

    @Test
    fun allGetAgeRangeExceptionsCaptureTypeAndMessage() = runTest(dispatcher) {
        val cases = listOf(
            GetAgeRangeProviderConfigurationException("GMS too old") to AgeRangeErrorKind.PROVIDER_CONFIGURATION,
            GetAgeRangeUnavailableException("Region not eligible") to AgeRangeErrorKind.UNAVAILABLE,
            GetAgeRangeInterruptedException("User canceled") to AgeRangeErrorKind.INTERRUPTED,
            GetAgeRangeUnknownException("Unexpected provider error") to AgeRangeErrorKind.UNKNOWN
        )
        val viewModel = newViewModel()

        for ((exception, expectedKind) in cases) {
            viewModel.requestAgeRange { throw exception }
            advanceUntilIdle()

            val failure = viewModel.uiState.value.result as CallResult.Failure
            assertEquals(exception.javaClass.simpleName, failure.exceptionType)
            assertEquals(expectedKind, failure.errorKind)
            assertEquals(exception.type, failure.errorType)
            assertEquals(exception.errorMessage.toString(), failure.errorMessage)
        }
    }

    @Test
    fun genericExceptionIsCapturedWithoutCrashing() = runTest(dispatcher) {
        val viewModel = newViewModel()

        viewModel.requestAgeRange { throw IllegalStateException("boom") }
        advanceUntilIdle()

        val failure = viewModel.uiState.value.result as CallResult.Failure
        assertEquals("IllegalStateException", failure.exceptionType)
        assertEquals(AgeRangeErrorKind.OTHER, failure.errorKind)
        assertNull(failure.errorType)
        assertEquals("boom", failure.errorMessage)
    }

    @Test
    fun overlappingRequestsAreIgnoredAndNewRequestClearsOldResult() = runTest(dispatcher) {
        val viewModel = newViewModel()
        viewModel.requestAgeRange {
            GetAgeRangeResponse(18, null, GetAgeRangeResponse.ASSURANCE_TIER_UNSPECIFIED)
        }
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.result is CallResult.Success)

        val pending = CompletableDeferred<GetAgeRangeResponse>()
        var started = 0
        viewModel.requestAgeRange {
            started++
            pending.await()
        }
        assertTrue(viewModel.uiState.value.isLoading)
        assertNull(viewModel.uiState.value.result)

        // Second request while first is in flight must be ignored.
        viewModel.requestAgeRange {
            started++
            GetAgeRangeResponse(21, null, GetAgeRangeResponse.ASSURANCE_TIER_A)
        }
        dispatcher.scheduler.runCurrent()
        assertEquals(1, started)

        pending.complete(GetAgeRangeResponse(16, 17, GetAgeRangeResponse.ASSURANCE_TIER_B))
        advanceUntilIdle()

        val success = viewModel.uiState.value.result as CallResult.Success
        assertEquals(16, success.value.lowerAgeBound)
        assertEquals(17, success.value.upperAgeBound)
    }

    private fun newViewModel(clock: () -> Long = { 0L }) = MainViewModel(
        createManager = { error("Not used directly in JVM unit tests") },
        clock = clock
    )
}
