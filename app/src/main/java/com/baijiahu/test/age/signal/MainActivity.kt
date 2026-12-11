package com.baijiahu.test.age.signal

import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.ProgressBar
import android.widget.TextView
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.credentials.agesignals.GetAgeRangeResponse
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        findViewById<TextView>(R.id.tvTitle).text = getString(R.string.title, BuildConfig.AGE_SIGNALS_VERSION)
        findViewById<TextView>(R.id.tvMeta).text = getString(
            R.string.api_meta,
            BuildConfig.APPLICATION_ID,
            BuildConfig.AGE_SIGNALS_VERSION
        )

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

        val fetchButton = findViewById<Button>(R.id.btnFetch)
        val progress = findViewById<ProgressBar>(R.id.progressBar)
        val results = findViewById<TextView>(R.id.tvResults)

        findViewById<Button>(R.id.btnPrivacyPolicy).setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle(R.string.privacy_policy_title)
                .setMessage(R.string.privacy_policy_body)
                .setPositiveButton(android.R.string.ok, null)
                .show()
        }

        fetchButton.setOnClickListener { viewModel.getAgeRange(this) }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    fetchButton.isEnabled = !state.isLoading
                    progress.isVisible = state.isLoading
                    results.text = renderResult(state)
                }
            }
        }
    }

    private fun renderResult(state: AgeSignalUiState): String {
        if (state.isLoading) return getString(R.string.loading)
        return when (val result = state.result) {
            null -> getString(R.string.not_run)
            is CallResult.Success -> getString(
                R.string.result_timing,
                formatAgeRange(result.value),
                result.elapsedMs
            )
            is CallResult.Failure -> {
                val base = getString(
                    R.string.error_value,
                    result.exceptionType,
                    result.errorType ?: getString(R.string.not_available),
                    result.errorMessage ?: "null"
                )
                val help = errorHelp(result.errorKind)
                val message = if (help != null) "$base\n\n$help" else base
                getString(R.string.result_timing, message, result.elapsedMs)
            }
        }
    }

    private fun formatAgeRange(data: AgeRangeData): String {
        val rangeSummary = if (data.upperAgeBound == null) {
            getString(R.string.range_open_ended, data.lowerAgeBound)
        } else {
            getString(R.string.range_bounded, data.lowerAgeBound, data.upperAgeBound)
        }
        val upperLabel = data.upperAgeBound?.toString() ?: getString(R.string.upper_bound_open)
        return getString(
            R.string.signals_value,
            rangeSummary,
            data.lowerAgeBound.toString(),
            upperLabel,
            tierLabel(data.assuranceTier)
        )
    }

    private fun tierLabel(code: Int): String {
        val name = when (code) {
            GetAgeRangeResponse.ASSURANCE_TIER_UNSPECIFIED -> "ASSURANCE_TIER_UNSPECIFIED"
            GetAgeRangeResponse.ASSURANCE_TIER_A -> "ASSURANCE_TIER_A"
            GetAgeRangeResponse.ASSURANCE_TIER_B -> "ASSURANCE_TIER_B"
            else -> null
        }
        return if (name == null) {
            getString(R.string.unknown_code, code)
        } else {
            getString(R.string.named_code, name, code)
        }
    }

    private fun errorHelp(kind: AgeRangeErrorKind): String? = when (kind) {
        AgeRangeErrorKind.PROVIDER_CONFIGURATION -> getString(R.string.provider_config_help)
        AgeRangeErrorKind.UNAVAILABLE -> getString(R.string.unavailable_help)
        AgeRangeErrorKind.INTERRUPTED -> getString(R.string.interrupted_help)
        AgeRangeErrorKind.UNKNOWN, AgeRangeErrorKind.OTHER -> null
    }
}
