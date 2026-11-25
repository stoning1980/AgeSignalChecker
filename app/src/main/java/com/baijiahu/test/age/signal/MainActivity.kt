package com.baijiahu.test.age.signal

import android.os.Bundle
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.ProgressBar
import android.widget.Spinner
import android.widget.TextView
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.play.agesignals.model.AgeRangeSource
import com.google.android.play.agesignals.model.AgeSignalsErrorCode
import com.google.android.play.agesignals.model.AgeSignalsStatus
import com.google.android.play.agesignals.model.ApplicableAgeFeature
import com.google.android.play.agesignals.model.SignificantChangeStatus
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        findViewById<TextView>(R.id.tvTitle).text = getString(R.string.title, BuildConfig.AGE_SIGNALS_VERSION)

        val rootScroll = findViewById<View>(R.id.rootScroll)
        val basePadding = rootScroll.paddingTop
        ViewCompat.setOnApplyWindowInsetsListener(rootScroll) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.updatePadding(
                left = basePadding + bars.left,
                top = basePadding + bars.top,
                right = basePadding + bars.right,
                bottom = basePadding + bars.bottom
            )
            insets
        }

        val scenarioSpinner = findViewById<Spinner>(R.id.scenarioSpinner)
        val featuresButton = findViewById<Button>(R.id.btnFeatures)
        val accessButton = findViewById<Button>(R.id.btnRequestAccess)
        val checkButton = findViewById<Button>(R.id.btnFetch)
        val progress = findViewById<ProgressBar>(R.id.progressBar)
        val features = findViewById<TextView>(R.id.tvFeatures)
        val access = findViewById<TextView>(R.id.tvAccess)
        val signals = findViewById<TextView>(R.id.tvResults)

        scenarioSpinner.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            SyntheticScenario.entries.map { getString(it.label) }
        ).apply { setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
        scenarioSpinner.setSelection(viewModel.uiState.value.scenario.ordinal)
        scenarioSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>, view: View?, position: Int, id: Long) {
                viewModel.selectScenario(SyntheticScenario.entries[position])
            }

            override fun onNothingSelected(parent: AdapterView<*>) = Unit
        }

        featuresButton.setOnClickListener { viewModel.getApplicableAgeFeatures() }
        accessButton.setOnClickListener { viewModel.requestAgeSignalsAccess(this) }
        checkButton.setOnClickListener { viewModel.checkAgeSignals() }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    val idle = state.active == null
                    scenarioSpinner.isEnabled = idle
                    featuresButton.isEnabled = idle
                    accessButton.isEnabled = idle
                    checkButton.isEnabled = state.canCheck
                    progress.isVisible = !idle
                    features.text = renderResult(state.features, state.active == Operation.FEATURES) { codes ->
                        getString(R.string.features_value, codes.sorted().joinToString(", ", "[", "]") {
                            valueLabel(it, if (it == ApplicableAgeFeature.MANDATORY_SHARING) "MANDATORY_SHARING" else null)
                        })
                    }
                    access.text = renderResult(state.access, state.active == Operation.ACCESS, ::formatAccess)
                    signals.text = if (state.check == null && state.active != Operation.CHECK && !state.canCheck) {
                        getString(R.string.check_requires_access)
                    } else {
                        renderResult(state.check, state.active == Operation.CHECK, ::formatSignals)
                    }
                }
            }
        }
    }

    private fun <T> renderResult(result: CallResult<T>?, loading: Boolean, format: (T) -> String): String {
        if (loading) return getString(R.string.loading)
        return when (result) {
            null -> getString(R.string.not_run)
            is CallResult.Success -> getString(R.string.result_timing, format(result.value), result.elapsedMs)
            is CallResult.Failure -> getString(
                R.string.result_timing,
                getString(R.string.error_value, valueLabel(result.errorCode, errorName(result.errorCode)), result.exceptionType),
                result.elapsedMs
            )
        }
    }

    private fun formatAccess(code: Int?): String {
        val name = when (code) {
            AgeSignalsStatus.UNSPECIFIED -> "UNSPECIFIED"
            AgeSignalsStatus.SHARED -> "SHARED"
            AgeSignalsStatus.NOT_SHARED -> "NOT_SHARED"
            AgeSignalsStatus.VERIFICATION_REQUIRED -> "VERIFICATION_REQUIRED"
            else -> null
        }
        val status = getString(R.string.access_value, valueLabel(code, name))
        return when (code) {
            AgeSignalsStatus.NOT_SHARED -> "$status\n${getString(R.string.not_shared_help)}"
            AgeSignalsStatus.VERIFICATION_REQUIRED -> "$status\n${getString(R.string.verify_help)}"
            else -> status
        }
    }

    private fun formatSignals(signals: CheckedSignals): String {
        val source = when (signals.rangeSource) {
            AgeRangeSource.UNSPECIFIED -> "UNSPECIFIED"
            AgeRangeSource.TIER_A -> "TIER_A"
            AgeRangeSource.TIER_B -> "TIER_B"
            AgeRangeSource.TIER_C -> "TIER_C"
            AgeRangeSource.TIER_D -> "TIER_D"
            else -> null
        }
        val approval = when (signals.approvalStatus) {
            SignificantChangeStatus.UNSPECIFIED -> "UNSPECIFIED"
            SignificantChangeStatus.APPROVED -> "APPROVED"
            SignificantChangeStatus.PENDING -> "PENDING"
            SignificantChangeStatus.DECLINED -> "DECLINED"
            else -> null
        }
        val date = signals.approvalDateMs?.let {
            SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).apply { timeZone = TimeZone.getTimeZone("UTC") }.format(Date(it))
        }
        return getString(
            R.string.signals_value,
            valueLabel(signals.rangeSource, source),
            signals.ageLower.toString(),
            signals.ageUpper.toString(),
            valueLabel(signals.approvalStatus, approval),
            date.toString(),
            if (signals.hasInstallId) getString(R.string.id_present) else "null"
        )
    }

    private fun valueLabel(code: Int?, name: String?): String = when {
        code == null -> "null"
        name == null -> getString(R.string.unknown_code, code)
        else -> getString(R.string.named_code, name, code)
    }

    private fun errorName(code: Int?): String? = when (code) {
        AgeSignalsErrorCode.NO_ERROR -> "NO_ERROR"
        AgeSignalsErrorCode.API_NOT_AVAILABLE -> "API_NOT_AVAILABLE"
        AgeSignalsErrorCode.PLAY_STORE_NOT_FOUND -> "PLAY_STORE_NOT_FOUND"
        AgeSignalsErrorCode.NETWORK_ERROR -> "NETWORK_ERROR"
        AgeSignalsErrorCode.PLAY_SERVICES_NOT_FOUND -> "PLAY_SERVICES_NOT_FOUND"
        AgeSignalsErrorCode.CANNOT_BIND_TO_SERVICE -> "CANNOT_BIND_TO_SERVICE"
        AgeSignalsErrorCode.PLAY_STORE_VERSION_OUTDATED -> "PLAY_STORE_VERSION_OUTDATED"
        AgeSignalsErrorCode.PLAY_SERVICES_VERSION_OUTDATED -> "PLAY_SERVICES_VERSION_OUTDATED"
        AgeSignalsErrorCode.CLIENT_TRANSIENT_ERROR -> "CLIENT_TRANSIENT_ERROR"
        AgeSignalsErrorCode.APP_NOT_OWNED -> "APP_NOT_OWNED"
        AgeSignalsErrorCode.SDK_VERSION_OUTDATED -> "SDK_VERSION_OUTDATED"
        AgeSignalsErrorCode.DEVICE_NOT_SUPPORTED -> "DEVICE_NOT_SUPPORTED"
        AgeSignalsErrorCode.INTERNAL_ERROR -> "INTERNAL_ERROR"
        else -> null
    }
}
