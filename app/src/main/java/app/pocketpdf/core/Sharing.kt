package app.pocketpdf.core

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.webkit.MimeTypeMap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Files only leave the app through the system share sheet or a Save dialog the person confirms. */
object Sharing {

    fun mimeFor(file: File): String {
        val ext = file.extension.lowercase()
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: when (ext) {
            "pdf" -> "application/pdf"
            else -> "application/octet-stream"
        }
    }

    /** Copies [file] to the share folder under a readable name and returns that copy. */
    fun stage(context: Context, file: File, displayName: String): File {
        val dir = File(context.cacheDir, "share").apply { mkdirs() }
        val target = File(dir, sanitize(displayName))
        file.copyTo(target, overwrite = true)
        return target
    }

    fun clearStaged(context: Context) {
        File(context.cacheDir, "share").deleteRecursively()
    }

    fun uriFor(context: Context, staged: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.files", staged)

    fun sanitize(name: String): String {
        val cleaned = name.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim().ifEmpty { "file" }
        return cleaned.take(120)
    }

    fun shareFile(context: Context, file: File, displayName: String) {
        val staged = stage(context, file, displayName)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeFor(staged)
            putExtra(Intent.EXTRA_STREAM, uriFor(context, staged))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        launchChooser(context, intent)
    }

    fun shareFiles(context: Context, files: List<File>) {
        if (files.size == 1) {
            shareFile(context, files[0], files[0].name)
            return
        }
        val uris = ArrayList<Uri>()
        for (f in files) uris.add(uriFor(context, stage(context, f, f.name)))
        val intent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = files.map { mimeFor(it) }.distinct().singleOrNull() ?: "*/*"
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            clipData = ClipData.newRawUri(null, uris[0]).also { clip ->
                for (i in 1 until uris.size) clip.addItem(ClipData.Item(uris[i]))
            }
        }
        launchChooser(context, intent)
    }

    fun shareText(context: Context, text: String, subject: String? = null) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
            if (subject != null) putExtra(Intent.EXTRA_SUBJECT, subject)
        }
        launchChooser(context, intent)
    }

    fun copyText(context: Context, text: String) {
        val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        manager.setPrimaryClip(ClipData.newPlainText("Pocket PDF", text))
    }

    private fun launchChooser(context: Context, intent: Intent) {
        val chooser = Intent.createChooser(intent, "Share")
        if (context !is Activity) chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }

    fun copyToUri(context: Context, source: File, target: Uri): Boolean = try {
        context.contentResolver.openOutputStream(target)?.use { out ->
            source.inputStream().use { it.copyTo(out) }
        } != null
    } catch (e: Exception) {
        false
    }
}

/**
 * Returns a function that asks the person where to save a file (the system Save dialog) and
 * copies it there. [onDone] gets true on success, false if cancelled or failed.
 */
@Composable
fun rememberFileSaver(mime: String, onDone: (Boolean) -> Unit): (File, String) -> Unit {
    val context = LocalContext.current
    var pending by remember { mutableStateOf<File?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(mime)) { uri ->
        val file = pending
        pending = null
        if (uri == null || file == null) {
            onDone(false)
        } else {
            onDone(Sharing.copyToUri(context, file, uri))
        }
    }
    return remember(launcher) {
        { file: File, name: String ->
            pending = file
            launcher.launch(name)
        }
    }
}

/** Like [rememberFileSaver], but copies several files into a folder the person picks. */
@Composable
fun rememberFolderSaver(onDone: (Int) -> Unit): (List<File>) -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<List<File>>(emptyList()) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { tree ->
        val files = pending
        pending = emptyList()
        if (tree == null || files.isEmpty()) {
            onDone(0)
        } else {
            scope.launch {
                val saved = withContext(Dispatchers.IO) { copyIntoTree(context, tree, files) }
                onDone(saved)
            }
        }
    }
    return remember(launcher) {
        { files: List<File> ->
            pending = files
            launcher.launch(null)
        }
    }
}

private fun copyIntoTree(context: Context, tree: Uri, files: List<File>): Int {
    val resolver = context.contentResolver
    val parent = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
    var saved = 0
    for (file in files) {
        try {
            val created = DocumentsContract.createDocument(resolver, parent, Sharing.mimeFor(file), file.name) ?: continue
            resolver.openOutputStream(created)?.use { out -> file.inputStream().use { it.copyTo(out) } }
            saved++
        } catch (e: Exception) {
            // skip this file and carry on with the rest
        }
    }
    return saved
}
