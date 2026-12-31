package dev.anupam.g1axscan

import android.app.Application
import dev.anupam.g1axscan.core.crash.CrashHandler
import dev.anupam.g1axscan.core.data.AiChatStore
import dev.anupam.g1axscan.core.data.FileStore
import dev.anupam.g1axscan.core.data.G1Database
import dev.anupam.g1axscan.core.data.G1Repository
import dev.anupam.g1axscan.core.data.KeystoreSecretBox
import dev.anupam.g1axscan.core.data.PrefsStore
import dev.anupam.g1axscan.core.data.ScanDraftStore
import dev.anupam.g1axscan.core.engine.AiClient
import dev.anupam.g1axscan.core.engine.OcrEngine
import dev.anupam.g1axscan.core.engine.PdfEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class G1Container(app: Application) {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val prefsStore = PrefsStore(app)
    val secretBox = KeystoreSecretBox(app)
    val aiChatStore = AiChatStore(app)
    val scanDraftStore = ScanDraftStore(app)
    val database = G1Database.get(app)
    val fileStore = FileStore(app)
    val repository = G1Repository(database, fileStore)
    val ocrEngine = OcrEngine()
    val pdfEngine = PdfEngine(app)
    val aiClient = AiClient()
}

class G1axScanApp : Application() {
    lateinit var container: G1Container
        private set

    override fun onCreate() {
        super.onCreate()
        CrashHandler.install(this)
        container = G1Container(this)
    }
}
