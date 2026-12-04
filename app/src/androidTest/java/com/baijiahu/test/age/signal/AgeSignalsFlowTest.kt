package com.baijiahu.test.age.signal

import android.os.SystemClock
import android.widget.Button
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.android.gms.tasks.TaskCompletionSource
import com.google.android.play.agesignals.AgeSignalsAccessResult
import com.google.android.play.agesignals.AgeSignalsException
import com.google.android.play.agesignals.AgeSignalsManager
import com.google.android.play.agesignals.AgeSignalsResult
import com.google.android.play.agesignals.ApplicableAgeFeaturesRequest
import com.google.android.play.agesignals.ApplicableAgeFeaturesResult
import com.google.android.play.agesignals.model.AgeRangeSource
import com.google.android.play.agesignals.model.AgeSignalsErrorCode
import com.google.android.play.agesignals.model.AgeSignalsStatus
import com.google.android.play.agesignals.model.ApplicableAgeFeature
import com.google.android.play.agesignals.model.SignificantChangeStatus
import com.google.android.play.agesignals.testing.FakeAgeSignalsManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AgeSignalsFlowTest {
    @Test
    fun launchDoesNotRequestAccess() = withActivity { screen ->
        screen.recreate()
        screen.onActivity {
            assertTrue(it.findViewById<Button>(R.id.btnFeatures).isEnabled)
            assertTrue(it.findViewById<Button>(R.id.btnRequestAccess).isEnabled)
            assertFalse(it.findViewById<Button>(R.id.btnFetch).isEnabled)
            assertEquals("Not run", it.findViewById<TextView>(R.id.tvAccess).text.toString())
        }
    }

    @Test
    fun mandatoryFeatureDoesNotGrantAccessAndSignalsKeepOnlyInstallIdPresence() = withActivity { screen ->
        val fake = fakeSharing()
        fake.setNextApplicableAgeFeaturesResult(
            ApplicableAgeFeaturesResult.builder().setFeatures(setOf(ApplicableAgeFeature.MANDATORY_SHARING)).build()
        )
        val model = screen.model(fake)
        screen.onActivity {
            model.getApplicableAgeFeatures()
            model.checkAgeSignals()
        }
        await { model.uiState.value.features is CallResult.Success }
        assertFalse(model.uiState.value.canCheck)
        assertNull(model.uiState.value.check)

        screen.onActivity { model.requestAgeSignalsAccess(it) }
        await { model.uiState.value.canCheck }
        screen.onActivity { model.checkAgeSignals() }
        await { model.uiState.value.check is CallResult.Success }
        val result = (model.uiState.value.check as CallResult.Success).value
        assertEquals(AgeRangeSource.TIER_B, result.rangeSource)
        assertEquals(13, result.ageLower)
        assertEquals(15, result.ageUpper)
        assertEquals(SignificantChangeStatus.APPROVED, result.approvalStatus)
        assertTrue(result.hasInstallId)
        assertFalse(result.toString().contains("fixture-install-id"))
    }

    @Test
    fun optionalFeatureFailureAndEmptyResultDoNotBlockAccessRequest() = withActivity { screen ->
        val fake = fakeSharing()
        for (error in listOf(AgeSignalsErrorCode.NETWORK_ERROR, AgeSignalsErrorCode.DEVICE_NOT_SUPPORTED, null)) {
            if (error == null) {
                fake.setNextApplicableAgeFeaturesResult(
                    ApplicableAgeFeaturesResult.builder().setFeatures(emptySet()).build()
                )
            } else {
                fake.setNextApplicableAgeFeaturesException(AgeSignalsException(error))
            }
            val model = screen.model(fake)
            screen.onActivity { model.getApplicableAgeFeatures() }
            await { model.uiState.value.features != null }
            val result = model.uiState.value.features
            if (error == null) {
                assertEquals(emptySet<Int>(), (result as CallResult.Success).value)
            } else {
                assertEquals(error, (result as CallResult.Failure).errorCode)
            }
            assertFalse(model.uiState.value.canCheck)
            screen.onActivity { model.requestAgeSignalsAccess(it) }
            await { model.uiState.value.canCheck }
        }
    }

    @Test
    fun accessRecheckClearsPreviousGrantAndResultOnDenialVerificationOrFailure() = withActivity { screen ->
        for (status in listOf(AgeSignalsStatus.NOT_SHARED, AgeSignalsStatus.VERIFICATION_REQUIRED, null)) {
            val fake = fakeSharing()
            val model = screen.model(fake)
            screen.onActivity { model.requestAgeSignalsAccess(it) }
            await { model.uiState.value.canCheck }
            screen.onActivity { model.checkAgeSignals() }
            await { model.uiState.value.check is CallResult.Success }

            if (status == null) {
                fake.setNextRequestAgeSignalsAccessException(AgeSignalsException(AgeSignalsErrorCode.APP_NOT_OWNED))
            } else {
                fake.setAccessStatus(status)
            }
            screen.onActivity { model.requestAgeSignalsAccess(it) }
            await { model.uiState.value.access != null }
            val result = model.uiState.value.access
            if (status == null) {
                assertEquals(AgeSignalsErrorCode.APP_NOT_OWNED, (result as CallResult.Failure).errorCode)
            } else {
                assertEquals(status, (result as CallResult.Success).value)
            }
            assertFalse(model.uiState.value.canCheck)
            assertNull(model.uiState.value.check)
        }
    }

    @Test
    fun overlappingTapsDoNotStartAnotherCall() = withActivity { screen ->
        val pending = TaskCompletionSource<ApplicableAgeFeaturesResult>()
        var started = 0
        val manager = object : AgeSignalsManager by fakeSharing() {
            override fun getApplicableAgeFeatures(request: ApplicableAgeFeaturesRequest) =
                pending.task.also { started++ }
        }
        val model = screen.model(manager)
        screen.onActivity {
            model.getApplicableAgeFeatures()
            model.getApplicableAgeFeatures()
            model.requestAgeSignalsAccess(it)
            assertEquals(1, started)
            assertNull(model.uiState.value.access)
        }
        pending.setResult(ApplicableAgeFeaturesResult.builder().setFeatures(emptySet()).build())
        await { model.uiState.value.features is CallResult.Success }
    }

    private fun fakeSharing() = FakeAgeSignalsManager().apply {
        setAccessStatus(AgeSignalsStatus.SHARED)
        setNextAgeSignalsResult(AgeSignalsResult.builder()
            .setAgeRangeSource(AgeRangeSource.TIER_B)
            .setAgeLower(13)
            .setAgeUpper(15)
            .setSignificantChangeStatus(SignificantChangeStatus.APPROVED)
            .setInstallId("fixture-install-id")
            .build())
    }

    private fun FakeAgeSignalsManager.setAccessStatus(status: Int) {
        setNextAgeSignalsAccessResult(AgeSignalsAccessResult.builder().setAgeSignalsStatus(status).build())
    }

    private fun ActivityScenario<MainActivity>.model(manager: AgeSignalsManager): MainViewModel {
        lateinit var model: MainViewModel
        onActivity { model = MainViewModel(it.application) { manager } }
        return model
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
