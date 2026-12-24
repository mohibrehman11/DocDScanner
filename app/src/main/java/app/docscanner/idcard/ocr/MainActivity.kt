package app.docscanner.idcard.ocr

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.docscanner.idcard.ocr.ads.AdManager
import app.docscanner.idcard.ocr.ads.ConsentManager
import app.docscanner.idcard.ocr.domain.model.AppSettings
import app.docscanner.idcard.ocr.domain.repository.SettingsRepository
import app.docscanner.idcard.ocr.presentation.components.BiometricLockOverlay
import app.docscanner.idcard.ocr.presentation.navigation.DocScannerNavGraph
import app.docscanner.idcard.ocr.presentation.theme.DocScannerTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    @Inject
    lateinit var settingsRepository: SettingsRepository

    @Inject
    lateinit var consentManager: ConsentManager

    @Inject
    lateinit var adManager: AdManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        consentManager.gatherConsent(this) { canRequest ->
            if (canRequest) {
                adManager.initializeIfConsented()
            }
        }

        setContent {
            val settings by settingsRepository.settings.collectAsStateWithLifecycle(
                initialValue = AppSettings()
            )
            val canRequestAds by consentManager.canRequestAds.collectAsStateWithLifecycle()

            var isUnlocked by rememberSaveable { mutableStateOf(false) }

            LaunchedEffect(settings.preventScreenshots) {
                if (settings.preventScreenshots) {
                    window.setFlags(
                        WindowManager.LayoutParams.FLAG_SECURE,
                        WindowManager.LayoutParams.FLAG_SECURE
                    )
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            val requiresAuth = settings.biometricLockEnabled && !isUnlocked
            LaunchedEffect(requiresAuth) {
                if (requiresAuth) {
                    authenticateUser(onSuccess = { isUnlocked = true })
                }
            }

            DocScannerTheme(
                themeMode = settings.themeMode,
                accentPalette = settings.accentPalette
            ) {
                if (requiresAuth) {
                    BiometricLockOverlay(
                        onUnlockClick = {
                            authenticateUser(onSuccess = { isUnlocked = true })
                        }
                    )
                } else {
                    DocScannerNavGraph(
                        adManager = adManager,
                        consentManager = consentManager,
                        canRequestAds = canRequestAds,
                        isAdFreeActive = settings.isAdFreeActive()
                    )
                }
            }
        }
    }

    private fun authenticateUser(onSuccess: () -> Unit) {
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL

        val canAuth = BiometricManager.from(this).canAuthenticate(authenticators)
        if (canAuth != BiometricManager.BIOMETRIC_SUCCESS) {
            // Device has no biometric or lock-screen PIN set; do not lock the user out
            onSuccess()
            return
        }

        val executor = ContextCompat.getMainExecutor(this)
        val prompt = BiometricPrompt(
            this,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    onSuccess()
                }
            }
        )

        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock DocID Scanner")
            .setSubtitle("Verify your identity to access your private scans")
            .setAllowedAuthenticators(authenticators)
            .build()

        prompt.authenticate(promptInfo)
    }
}
