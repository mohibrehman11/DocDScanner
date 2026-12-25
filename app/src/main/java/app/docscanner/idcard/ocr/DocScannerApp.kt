package app.docscanner.idcard.ocr

import android.app.Application
import app.docscanner.idcard.ocr.util.CrashReporter
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class DocScannerApp : Application() {

    @Inject
    lateinit var crashReporter: CrashReporter

    override fun onCreate() {
        super.onCreate()
        crashReporter.configure()
        PDFBoxResourceLoader.init(applicationContext)
    }
}
