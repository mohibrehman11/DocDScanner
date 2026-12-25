package app.docscanner.idcard.ocr.util

import app.docscanner.idcard.ocr.BuildConfig
import com.google.firebase.crashlytics.FirebaseCrashlytics
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Privacy-safe Firebase Crashlytics wrapper.
 * Logs only technical breadcrumbs and non-fatal exceptions — never document titles,
 * OCR text, ID details, or user file paths.
 */
@Singleton
class CrashReporter @Inject constructor() {

    private val crashlytics: FirebaseCrashlytics
        get() = FirebaseCrashlytics.getInstance()

    fun configure() {
        crashlytics.setCrashlyticsCollectionEnabled(!BuildConfig.DEBUG)
        crashlytics.setCustomKey("app_version", BuildConfig.VERSION_NAME)
        crashlytics.setCustomKey("build_type", BuildConfig.BUILD_TYPE)
    }

    fun logBreadcrumb(event: String) {
        runCatching {
            crashlytics.log(event)
        }
    }

    fun recordNonFatal(area: String, throwable: Throwable) {
        runCatching {
            crashlytics.setCustomKey("last_error_area", area)
            crashlytics.recordException(throwable)
        }
    }
}
