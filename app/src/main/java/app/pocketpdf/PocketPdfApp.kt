package app.pocketpdf

import android.app.Application
import app.pocketpdf.work.TrashPurgeWorker

class PocketPdfApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        TrashPurgeWorker.schedule(this)
    }
}
