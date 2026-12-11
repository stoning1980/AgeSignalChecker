package com.baijiahu.test.age.signal

internal enum class AgeRangeErrorKind {
    PROVIDER_CONFIGURATION,
    UNAVAILABLE,
    INTERRUPTED,
    UNKNOWN,
    OTHER
}

internal data class AgeSignalUiState(
    val isLoading: Boolean = false,
    val result: CallResult<AgeRangeData>? = null
)

internal sealed interface CallResult<out T> {
    val elapsedMs: Long

    data class Success<T>(val value: T, override val elapsedMs: Long) : CallResult<T>

    data class Failure(
        val exceptionType: String,
        val errorKind: AgeRangeErrorKind,
        val errorType: String?,
        val errorMessage: String?,
        override val elapsedMs: Long
    ) : CallResult<Nothing>
}

internal data class AgeRangeData(
    val lowerAgeBound: Int,
    val upperAgeBound: Int?,
    val assuranceTier: Int
)
