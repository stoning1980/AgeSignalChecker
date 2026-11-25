package com.baijiahu.test.age.signal

import android.os.SystemClock
import android.widget.Button
import android.widget.Spinner
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.android.gms.tasks.TaskCompletionSource
import com.google.android.play.agesignals.AgeSignalsAccessResult
import com.google.android.play.agesignals.AgeSignalsException
import com.google.android.play.agesignals.AgeSignalsManager
import com.google.android.play.agesignals.ApplicableAgeFeaturesRequest
import com.google.android.play.agesignals.ApplicableAgeFeaturesResult
import com.google.android.play.agesignals.model.AgeSignalsErrorCode
import com.google.android.play.agesignals.model.AgeSignalsStatus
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
    fun mandatoryAndVoluntaryFixturesRetainSeparateResultsAndResetOnSwitch() = withActivity { screen ->
        assertFalse(screen.enabled(R.id.btnFetch))
        screen.tap(R.id.btnFeatures)
        screen.expectText(R.id.tvFeatures, "MANDATORY_SHARING")
        screen.tap(R.id.btnRequestAccess)
        screen.expectText(R.id.tvAccess, "Status: SHARED")
        screen.tap(R.id.btnFetch)
        screen.expectText(R.id.tvResults, "TIER_D", "Age lower: 18", "Age upper: null", "Install ID: null")
        screen.recreate()
        screen.expectText(R.id.tvFeatures, "MANDATORY_SHARING")
        screen.expectText(R.id.tvResults, "TIER_D")
        assertTrue(screen.enabled(R.id.btnFetch))

        screen.choose(SyntheticScenario.VOLUNTARY_ADULT)
        screen.expectText(R.id.tvFeatures, "Not run")
        screen.expectText(R.id.tvAccess, "Not run")
        assertFalse(screen.enabled(R.id.btnFetch))
        screen.tap(R.id.btnFeatures)
        screen.expectText(R.id.tvFeatures, "Features: []")
        screen.tap(R.id.btnRequestAccess)
        screen.expectText(R.id.tvAccess, "Status: SHARED")
        screen.tap(R.id.btnFetch)
        screen.expectText(R.id.tvResults, "TIER_A", "Age lower: 18", "Age upper: null")

        screen.choose(SyntheticScenario.MANDATORY_ASSESSED)
        screen.expectText(R.id.tvAccess, "Not run")
        screen.tap(R.id.btnRequestAccess)
        screen.expectText(R.id.tvAccess, "Status: SHARED")
        screen.tap(R.id.btnFetch)
        screen.expectText(R.id.tvResults, "TIER_C")
    }

    @Test
    fun denialVerificationAndErrorsRemainDistinct() = withActivity { screen ->
        screen.choose(SyntheticScenario.VOLUNTARY_DENIAL)
        screen.expectText(R.id.tvFeatures, "Not run")
        screen.tap(R.id.btnRequestAccess)
        screen.expectText(R.id.tvAccess, "NOT_SHARED")
        assertFalse(screen.enabled(R.id.btnFetch))

        screen.choose(SyntheticScenario.VERIFY_FIRST)
        screen.expectText(R.id.tvAccess, "Not run")
        screen.tap(R.id.btnRequestAccess)
        screen.expectText(R.id.tvAccess, "VERIFICATION_REQUIRED", "Play Store")
        assertFalse(screen.enabled(R.id.btnFetch))

        screen.choose(SyntheticScenario.NETWORK_ERROR)
        screen.expectText(R.id.tvAccess, "Not run")
        screen.tap(R.id.btnFeatures)
        screen.expectText(R.id.tvFeatures, "NETWORK_ERROR (-3)")
        screen.tap(R.id.btnRequestAccess)
        screen.expectText(R.id.tvAccess, "Status: SHARED")

        screen.choose(SyntheticScenario.UNSUPPORTED_DEVICE)
        screen.expectText(R.id.tvAccess, "Not run")
        screen.tap(R.id.btnFeatures)
        screen.expectText(R.id.tvFeatures, "DEVICE_NOT_SUPPORTED (-11)")
        screen.tap(R.id.btnRequestAccess)
        screen.expectText(R.id.tvAccess, "DEVICE_NOT_SUPPORTED (-11)")
        assertFalse(screen.enabled(R.id.btnFetch))

        screen.choose(SyntheticScenario.UNKNOWN_FEATURE)
        screen.expectText(R.id.tvFeatures, "Not run")
        screen.tap(R.id.btnFeatures)
        screen.expectText(R.id.tvFeatures, "UNKNOWN (42)")
    }

    @Test
    fun rendersChangeStatusAndPreviousEffectiveDateWithoutExposingInstallId() = withActivity { screen ->
        val fixtures = mapOf(
            SyntheticScenario.SUPERVISED_APPROVED to ("APPROVED" to "2026-01-15"),
            SyntheticScenario.SUPERVISED_PENDING to ("PENDING" to "2026-01-08"),
            SyntheticScenario.SUPERVISED_DECLINED to ("DECLINED" to "2026-01-08")
        )
        fixtures.forEach { (scenario, expected) ->
            screen.choose(scenario)
            screen.expectText(R.id.tvAccess, "Not run")
            screen.tap(R.id.btnRequestAccess)
            screen.expectText(R.id.tvAccess, "Status: SHARED")
            screen.tap(R.id.btnFetch)
            screen.expectText(R.id.tvResults, "TIER_B", expected.first, expected.second, "present (not displayed)")
            assertFalse(screen.text(R.id.tvResults).contains("synthetic-install"))
        }

        screen.choose(SyntheticScenario.NULL_SIGNALS)
        screen.expectText(R.id.tvAccess, "Not run")
        screen.tap(R.id.btnRequestAccess)
        screen.expectText(R.id.tvAccess, "Status: SHARED")
        screen.tap(R.id.btnFetch)
        screen.expectText(R.id.tvResults, "Age range source: null", "Age lower: null", "Age upper: null")
    }

    @Test
    fun accessRecheckFailureClearsPreviousGrantAndDiscardsPreviousResult() = withActivity { screen ->
        val fake = FakeAgeSignalsManager()
        val model = MainViewModel { fake }
        val seededManager = SyntheticScenario.MANDATORY_ADULT.newManager()
        val modelWithResult = MainViewModel { seededManager }
        screen.onActivity { modelWithResult.requestAgeSignalsAccess(it) }
        await { modelWithResult.uiState.value.canCheck }
        screen.onActivity { modelWithResult.checkAgeSignals() }
        await { modelWithResult.uiState.value.check is CallResult.Success }
        seededManager.setNextRequestAgeSignalsAccessException(
            AgeSignalsException(AgeSignalsErrorCode.NETWORK_ERROR)
        )
        screen.onActivity { modelWithResult.requestAgeSignalsAccess(it) }
        await { modelWithResult.uiState.value.access is CallResult.Failure }
        assertFalse(modelWithResult.uiState.value.canCheck)
        assertNull(modelWithResult.uiState.value.check)

        fake.setNextAgeSignalsAccessResult(
            AgeSignalsAccessResult.builder().setAgeSignalsStatus(AgeSignalsStatus.SHARED).build()
        )
        screen.onActivity { model.requestAgeSignalsAccess(it) }
        await { model.uiState.value.canCheck }
        fake.setNextAgeSignalsAccessResult(
            AgeSignalsAccessResult.builder().setAgeSignalsStatus(AgeSignalsStatus.NOT_SHARED).build()
        )
        screen.onActivity { model.requestAgeSignalsAccess(it) }
        await { (model.uiState.value.access as? CallResult.Success)?.value == AgeSignalsStatus.NOT_SHARED }
        assertFalse(model.uiState.value.canCheck)

        fake.setNextAgeSignalsAccessResult(
            AgeSignalsAccessResult.builder().setAgeSignalsStatus(AgeSignalsStatus.SHARED).build()
        )
        screen.onActivity { model.requestAgeSignalsAccess(it) }
        await { model.uiState.value.canCheck }
        fake.setNextAgeSignalsAccessResult(
            AgeSignalsAccessResult.builder().setAgeSignalsStatus(AgeSignalsStatus.VERIFICATION_REQUIRED).build()
        )
        screen.onActivity { model.requestAgeSignalsAccess(it) }
        await { (model.uiState.value.access as? CallResult.Success)?.value == AgeSignalsStatus.VERIFICATION_REQUIRED }
        assertFalse(model.uiState.value.canCheck)
    }

    @Test
    fun overlappingTapsDoNotStartAnotherCall() = withActivity { screen ->
        val pending = TaskCompletionSource<ApplicableAgeFeaturesResult>()
        val fake = SyntheticScenario.MANDATORY_ADULT.newManager()
        var started = 0
        val manager = object : AgeSignalsManager by fake {
            override fun getApplicableAgeFeatures(request: ApplicableAgeFeaturesRequest) = pending.task.also { started++ }
        }
        val model = MainViewModel { manager }
        screen.onActivity {
            model.getApplicableAgeFeatures()
            model.getApplicableAgeFeatures()
            model.requestAgeSignalsAccess(it)
            model.selectScenario(SyntheticScenario.VOLUNTARY_ADULT)
            assertEquals(1, started)
            assertEquals(SyntheticScenario.MANDATORY_ADULT, model.uiState.value.scenario)
            assertNull(model.uiState.value.access)
        }
        pending.setResult(ApplicableAgeFeaturesResult.builder().setFeatures(emptySet()).build())
        await { model.uiState.value.features is CallResult.Success }
    }

    private fun withActivity(test: (ActivityScenario<MainActivity>) -> Unit) {
        ActivityScenario.launch(MainActivity::class.java).use(test)
    }

    private fun ActivityScenario<MainActivity>.tap(id: Int) = onActivity {
        val button = it.findViewById<Button>(id)
        assertTrue(button.isEnabled)
        button.performClick()
    }

    private fun ActivityScenario<MainActivity>.choose(scenario: SyntheticScenario) = onActivity {
        it.findViewById<Spinner>(R.id.scenarioSpinner).setSelection(scenario.ordinal)
    }

    private fun ActivityScenario<MainActivity>.enabled(id: Int): Boolean {
        var enabled = false
        onActivity { enabled = it.findViewById<Button>(id).isEnabled }
        return enabled
    }

    private fun ActivityScenario<MainActivity>.text(id: Int): String {
        var result = ""
        onActivity { result = it.findViewById<TextView>(id).text.toString() }
        return result
    }

    private fun ActivityScenario<MainActivity>.expectText(id: Int, vararg expected: String) = await {
        val actual = text(id)
        expected.all(actual::contains)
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
