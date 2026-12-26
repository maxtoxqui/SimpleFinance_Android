package com.simpleopen.finance

import android.graphics.Color
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.simpleopen.finance.simpleopen.theme.SimpleOpenTheme
import com.simpleopen.finance.simpleopen.theme.isEffectiveDarkTheme
import com.simpleopen.finance.ui.FinanceViewModel
import com.simpleopen.finance.ui.lock.AppLockOverlay
import com.simpleopen.finance.ui.navigation.SimpleFinanceNavHost

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val appContainer = (application as SimpleFinanceApp).container

        setContent {
            val financeViewModel: FinanceViewModel = viewModel(
                factory = FinanceViewModel.factory(
                    repository = appContainer.financeRepository,
                    preferencesRepository = appContainer.preferencesRepository,
                    lockSessionManager = appContainer.lockSessionManager,
                ),
            )
            val uiState by financeViewModel.uiState.collectAsStateWithLifecycle()
            val isLocked by financeViewModel.isLocked.collectAsStateWithLifecycle()

            val effectiveDark = isEffectiveDarkTheme(uiState.preferences.themeMode)
            LaunchedEffect(effectiveDark) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(
                        Color.TRANSPARENT,
                        Color.TRANSPARENT,
                    ) { effectiveDark },
                    navigationBarStyle = SystemBarStyle.auto(
                        Color.TRANSPARENT,
                        Color.TRANSPARENT,
                    ) { effectiveDark },
                )
            }

            val hideInRecents = uiState.preferences.hideInRecents
            LaunchedEffect(hideInRecents) {
                if (hideInRecents) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            SimpleOpenTheme(
                themeMode = uiState.preferences.themeMode,
                dynamicColor = uiState.preferences.dynamicColor,
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    SimpleFinanceNavHost(
                        uiState = uiState,
                        viewModel = financeViewModel,
                    )
                    if (isLocked && uiState.preferences.appLockEnabled) {
                        AppLockOverlay(
                            biometricEnabled = uiState.preferences.biometricEnabled,
                            onVerifyPasscode = financeViewModel::verifyAndUnlock,
                            onBiometricUnlocked = financeViewModel::unlockWithBiometric,
                        )
                    }
                }
            }
        }
    }
}
