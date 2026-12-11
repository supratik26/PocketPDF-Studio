package app.pocketpdf.ui

import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.pocketpdf.PocketPdfApp
import app.pocketpdf.ui.library.LibraryViewModel
import app.pocketpdf.ui.scan.ScanViewModel

/** Builds ViewModels from the [app.pocketpdf.AppContainer], no DI framework involved. */
object AppViewModelProvider {
    val Factory = viewModelFactory {
        initializer { LibraryViewModel(pocketApp().container.repository) }
        initializer { ScanViewModel(pocketApp()) }
    }
}

fun CreationExtras.pocketApp(): PocketPdfApp = this[APPLICATION_KEY] as PocketPdfApp
