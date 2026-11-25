package com.baijiahu.test.age.signal

import android.app.Activity
import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.tasks.Task
import com.google.android.play.agesignals.AgeSignalsAccessRequest
import com.google.android.play.agesignals.AgeSignalsAccessResult
import com.google.android.play.agesignals.AgeSignalsException
import com.google.android.play.agesignals.AgeSignalsManager
import com.google.android.play.agesignals.AgeSignalsRequest
import com.google.android.play.agesignals.AgeSignalsResult
import com.google.android.play.agesignals.ApplicableAgeFeaturesRequest
import com.google.android.play.agesignals.ApplicableAgeFeaturesResult
import com.google.android.play.agesignals.model.AgeRangeSource
import com.google.android.play.agesignals.model.AgeSignalsErrorCode
import com.google.android.play.agesignals.model.AgeSignalsStatus
import com.google.android.play.agesignals.model.ApplicableAgeFeature
import com.google.android.play.agesignals.model.SignificantChangeStatus
import com.google.android.play.agesignals.testing.FakeAgeSignalsManager
import java.util.Calendar
import java.util.GregorianCalendar
import java.util.TimeZone
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine

internal class MainViewModel(
    private val managerFor: (SyntheticScenario) -> AgeSignalsManager = SyntheticScenario::newManager
) : ViewModel() {
    private val _uiState = MutableStateFlow(AgeSignalUiState())
    val uiState = _uiState.asStateFlow()

    fun selectScenario(scenario: SyntheticScenario) {
        val state = _uiState.value
        if (state.active == null && state.scenario != scenario) {
            _uiState.value = AgeSignalUiState(scenario)
        }
    }

    fun getApplicableAgeFeatures() = runCall(
        operation = Operation.FEATURES,
        prepare = { it.copy(features = null) },
        request = {
            getApplicableAgeFeatures(ApplicableAgeFeaturesRequest.builder().build())
                .awaitResult().features().toSet()
        },
        store = { state, result -> state.copy(features = result) }
    )

    fun requestAgeSignalsAccess(activity: Activity) = runCall(
        operation = Operation.ACCESS,
        prepare = { it.copy(access = null, check = null) },
        request = {
            val request = AgeSignalsAccessRequest.builder().setActivity(activity).build()
            requestAgeSignalsAccess(request).awaitResult().ageSignalsStatus()
        },
        store = { state, result -> state.copy(access = result) }
    )

    fun checkAgeSignals() {
        if (!_uiState.value.canCheck) return
        runCall(
            operation = Operation.CHECK,
            prepare = { it.copy(check = null) },
            request = {
                val result = checkAgeSignals(AgeSignalsRequest.builder().build()).awaitResult()
                CheckedSignals(
                    rangeSource = result.ageRangeSource(),
                    ageLower = result.ageLower(),
                    ageUpper = result.ageUpper(),
                    approvalStatus = result.significantChangeStatus(),
                    approvalDateMs = result.significantChangeApprovalDate()?.time,
                    hasInstallId = result.installId() != null
                )
            },
            store = { state, result -> state.copy(check = result) }
        )
    }

    private fun <T> runCall(
        operation: Operation,
        prepare: (AgeSignalUiState) -> AgeSignalUiState,
        request: suspend AgeSignalsManager.() -> T,
        store: (AgeSignalUiState, CallResult<T>) -> AgeSignalUiState
    ) {
        val state = _uiState.value
        if (state.active != null) return
        _uiState.value = prepare(state).copy(active = operation)
        viewModelScope.launch {
            val start = SystemClock.elapsedRealtime()
            val result = try {
                CallResult.Success(managerFor(state.scenario).request(), SystemClock.elapsedRealtime() - start)
            } catch (error: CancellationException) {
                _uiState.value = _uiState.value.copy(active = null)
                throw error
            } catch (error: Exception) {
                CallResult.Failure(
                    errorCode = (error as? AgeSignalsException)?.errorCode,
                    exceptionType = error.javaClass.simpleName,
                    elapsedMs = SystemClock.elapsedRealtime() - start
                )
            }
            _uiState.value = store(_uiState.value, result).copy(active = null)
        }
    }

    private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { cont.resume(it) }
        addOnFailureListener { cont.resumeWithException(it) }
        addOnCanceledListener { cont.cancel() }
    }
}

internal enum class SyntheticScenario(
    val label: Int,
    private val mandatory: Boolean = false,
    private val access: Int = AgeSignalsStatus.SHARED,
    private val source: Int? = null,
    private val lower: Int? = null,
    private val upper: Int? = null,
    private val approval: Int? = null,
    private val featureError: Int? = null,
    private val extraFeature: Int? = null
) {
    MANDATORY_ADULT(R.string.case_mandatory_adult, true, source = AgeRangeSource.TIER_D, lower = 18),
    VOLUNTARY_ADULT(R.string.case_voluntary_adult, source = AgeRangeSource.TIER_A, lower = 18),
    MANDATORY_ASSESSED(R.string.case_mandatory_assessed, true, source = AgeRangeSource.TIER_C, lower = 18),
    VOLUNTARY_DENIAL(R.string.case_voluntary_denial, access = AgeSignalsStatus.NOT_SHARED),
    VERIFY_FIRST(R.string.case_verify_first, true, access = AgeSignalsStatus.VERIFICATION_REQUIRED),
    SUPERVISED_APPROVED(R.string.case_supervised_approved, true, source = AgeRangeSource.TIER_B,
        lower = 13, upper = 15, approval = SignificantChangeStatus.APPROVED),
    SUPERVISED_PENDING(R.string.case_supervised_pending, true, source = AgeRangeSource.TIER_B,
        lower = 13, upper = 15, approval = SignificantChangeStatus.PENDING),
    SUPERVISED_DECLINED(R.string.case_supervised_declined, true, source = AgeRangeSource.TIER_B,
        lower = 13, upper = 15, approval = SignificantChangeStatus.DECLINED),
    NULL_SIGNALS(R.string.case_null_signals),
    NETWORK_ERROR(R.string.case_network_error, featureError = AgeSignalsErrorCode.NETWORK_ERROR),
    UNSUPPORTED_DEVICE(R.string.case_unsupported_device, featureError = AgeSignalsErrorCode.DEVICE_NOT_SUPPORTED),
    UNKNOWN_FEATURE(R.string.case_unknown_feature, extraFeature = 42);

    fun newManager(): FakeAgeSignalsManager = FakeAgeSignalsManager().apply {
        val error = featureError
        if (error == null) {
            val features = buildSet {
                if (mandatory) add(ApplicableAgeFeature.MANDATORY_SHARING)
                extraFeature?.let { add(it) }
            }
            setNextApplicableAgeFeaturesResult(ApplicableAgeFeaturesResult.builder().setFeatures(features).build())
        } else {
            setNextApplicableAgeFeaturesException(AgeSignalsException(error))
            if (error == AgeSignalsErrorCode.DEVICE_NOT_SUPPORTED) {
                setNextRequestAgeSignalsAccessException(AgeSignalsException(error))
                setNextAgeSignalsException(AgeSignalsException(error))
                return@apply
            }
        }
        setNextAgeSignalsAccessResult(AgeSignalsAccessResult.builder().setAgeSignalsStatus(access).build())
        setNextAgeSignalsResult(AgeSignalsResult.builder().apply {
            source?.let { setAgeRangeSource(it) }
            lower?.let { setAgeLower(it) }
            upper?.let { setAgeUpper(it) }
            approval?.let {
                setSignificantChangeStatus(it)
                val date = GregorianCalendar(TimeZone.getTimeZone("UTC")).apply {
                    clear()
                    set(2026, Calendar.JANUARY, if (it == SignificantChangeStatus.APPROVED) 15 else 8)
                }
                setSignificantChangeApprovalDate(date.time)
                setInstallId("synthetic-install")
            }
        }.build())
    }
}
