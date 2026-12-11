package com.baijiahu.test.age.signal

import android.app.Activity
import android.content.Context
import android.os.SystemClock
import androidx.credentials.agesignals.AgeSignalManager
import androidx.credentials.agesignals.GetAgeRangeRequest
import androidx.credentials.agesignals.GetAgeRangeResponse
import androidx.credentials.agesignals.exceptions.GetAgeRangeException
import androidx.credentials.agesignals.exceptions.GetAgeRangeInterruptedException
import androidx.credentials.agesignals.exceptions.GetAgeRangeProviderConfigurationException
import androidx.credentials.agesignals.exceptions.GetAgeRangeUnavailableException
import androidx.credentials.agesignals.exceptions.GetAgeRangeUnknownException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal class MainViewModel(
    private val createManager: (Context) -> AgeSignalManager,
    private val clock: () -> Long
) : ViewModel() {
    constructor() : this(AgeSignalManager::create, SystemClock::elapsedRealtime)

    private val _uiState = MutableStateFlow(AgeSignalUiState())
    val uiState = _uiState.asStateFlow()

    // Pass an Activity context because PlayServicesAgeSignalProvider launches
    // AgeSignalHiddenActivity without FLAG_ACTIVITY_NEW_TASK when UI consent is required.
    fun getAgeRange(activity: Activity) = requestAgeRange {
        createManager(activity).getAgeRange(activity, GetAgeRangeRequest())
    }

    internal fun requestAgeRange(call: suspend () -> GetAgeRangeResponse) {
        if (_uiState.value.isLoading) return
        _uiState.value = AgeSignalUiState(isLoading = true, result = null)
        viewModelScope.launch {
            val start = clock()
            val result = try {
                val response = call()
                CallResult.Success(
                    value = AgeRangeData(
                        lowerAgeBound = response.lowerAgeBound,
                        upperAgeBound = response.upperAgeBound,
                        assuranceTier = response.assuranceTier
                    ),
                    elapsedMs = (clock() - start).coerceAtLeast(0L)
                )
            } catch (error: CancellationException) {
                _uiState.value = _uiState.value.copy(isLoading = false)
                throw error
            } catch (error: GetAgeRangeException) {
                CallResult.Failure(
                    exceptionType = error.javaClass.simpleName,
                    errorKind = when (error) {
                        is GetAgeRangeProviderConfigurationException -> AgeRangeErrorKind.PROVIDER_CONFIGURATION
                        is GetAgeRangeUnavailableException -> AgeRangeErrorKind.UNAVAILABLE
                        is GetAgeRangeInterruptedException -> AgeRangeErrorKind.INTERRUPTED
                        is GetAgeRangeUnknownException -> AgeRangeErrorKind.UNKNOWN
                        else -> AgeRangeErrorKind.OTHER
                    },
                    errorType = error.type,
                    errorMessage = error.errorMessage?.toString() ?: error.message,
                    elapsedMs = (clock() - start).coerceAtLeast(0L)
                )
            } catch (error: Exception) {
                CallResult.Failure(
                    exceptionType = error.javaClass.simpleName,
                    errorKind = AgeRangeErrorKind.OTHER,
                    errorType = null,
                    errorMessage = error.message,
                    elapsedMs = (clock() - start).coerceAtLeast(0L)
                )
            }
            _uiState.value = AgeSignalUiState(isLoading = false, result = result)
        }
    }
}
