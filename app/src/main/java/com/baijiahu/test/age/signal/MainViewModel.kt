package com.baijiahu.test.age.signal

import android.app.Activity
import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.tasks.Task
import com.google.android.play.agesignals.AgeSignalsAccessRequest
import com.google.android.play.agesignals.AgeSignalsException
import com.google.android.play.agesignals.AgeSignalsManager
import com.google.android.play.agesignals.AgeSignalsManagerFactory
import com.google.android.play.agesignals.AgeSignalsRequest
import com.google.android.play.agesignals.ApplicableAgeFeaturesRequest
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine

internal class MainViewModel(
    application: Application,
    createManager: () -> AgeSignalsManager
) : AndroidViewModel(application) {
    constructor(application: Application) : this(application, { AgeSignalsManagerFactory.create(application) })

    private val manager by lazy(createManager)
    private val _uiState = MutableStateFlow(AgeSignalUiState())
    val uiState = _uiState.asStateFlow()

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
                CallResult.Success(manager.request(), SystemClock.elapsedRealtime() - start)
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
