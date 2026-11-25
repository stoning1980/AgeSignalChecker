package com.baijiahu.test.age.signal

import com.google.android.play.agesignals.model.AgeSignalsStatus

internal enum class Operation { FEATURES, ACCESS, CHECK }

internal data class AgeSignalUiState(
    val scenario: SyntheticScenario = SyntheticScenario.MANDATORY_ADULT,
    val active: Operation? = null,
    val features: CallResult<Set<Int>>? = null,
    val access: CallResult<Int?>? = null,
    val check: CallResult<CheckedSignals>? = null
) {
    val canCheck: Boolean
        get() = active == null && (access as? CallResult.Success)?.value == AgeSignalsStatus.SHARED
}

internal sealed interface CallResult<out T> {
    val elapsedMs: Long

    data class Success<T>(val value: T, override val elapsedMs: Long) : CallResult<T>

    data class Failure(
        val errorCode: Int?,
        val exceptionType: String,
        override val elapsedMs: Long
    ) : CallResult<Nothing>
}

internal data class CheckedSignals(
    val rangeSource: Int?,
    val ageLower: Int?,
    val ageUpper: Int?,
    val approvalStatus: Int?,
    val approvalDateMs: Long?,
    val hasInstallId: Boolean
)
