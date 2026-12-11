package app.pocketpdf

import android.content.Context
import androidx.room.Room
import app.pocketpdf.core.SettingsStore
import app.pocketpdf.core.TtsReader
import app.pocketpdf.data.backup.BackupManager
import app.pocketpdf.data.db.AppDatabase
import app.pocketpdf.data.repo.DocumentRepository
import app.pocketpdf.engine.ocr.OcrEngine
import app.pocketpdf.engine.ocr.TessDataDownloader
import app.pocketpdf.engine.pdf.ExternalPdfManager
import app.pocketpdf.engine.pdf.PdfEngine
import app.pocketpdf.engine.pdf.UrlPdfFetcher

/**
 * Hand-rolled dependency container: one per process, created in [PocketPdfApp].
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val settings: SettingsStore by lazy { SettingsStore(appContext) }

    val database: AppDatabase by lazy {
        Room.databaseBuilder(appContext, AppDatabase::class.java, "pocketpdf.db")
            .addMigrations(AppDatabase.MIGRATION_1_2)
            .build()
    }

    /** PdfBox, PdfRenderer: reading, writing and rendering PDFs. */
    val pdf: PdfEngine by lazy { PdfEngine(appContext) }

    /** Temporary sessions for PDFs opened externally via ACTION_VIEW intents. */
    val externalPdfs: ExternalPdfManager by lazy { ExternalPdfManager(appContext, pdf) }

    /** ML Kit and Tesseract text recognition, barcode decoding. */
    val ocr: OcrEngine by lazy { OcrEngine(appContext) }

    /** Direct HTTP/HTTPS download helper for remote PDFs and Tesseract language packs. */
    val urlFetcher: UrlPdfFetcher by lazy { UrlPdfFetcher(appContext) }
    val tessDownloader: TessDataDownloader by lazy { TessDataDownloader(appContext) }

    /** Offline text-to-speech playback engine. */
    val tts: TtsReader by lazy { TtsReader(appContext) }

    val repository: DocumentRepository by lazy {
        DocumentRepository(appContext, database, pdf)
    }

    val backup: BackupManager by lazy { BackupManager(appContext, repository) }
}
