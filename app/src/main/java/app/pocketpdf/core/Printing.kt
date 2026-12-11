package app.pocketpdf.core

import android.content.Context
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import app.pocketpdf.engine.pdf.PdfEngine
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

enum class PrintParity(val label: String) {
    All("All pages"),
    Odd("Odd pages only"),
    Even("Even pages only"),
}

data class PrintPrepOptions(
    val pageRangeText: String = "",
    val parity: PrintParity = PrintParity.All,
    val reverseOrder: Boolean = false,
)

/** Hands an existing or range-filtered PDF file to the system print dialog. */
class PdfPrintAdapter(
    private val file: File,
    private val name: String,
    private val deleteOnFinish: Boolean = false,
) : PrintDocumentAdapter() {

    override fun onLayout(
        oldAttributes: PrintAttributes?,
        newAttributes: PrintAttributes?,
        cancellationSignal: CancellationSignal?,
        callback: LayoutResultCallback?,
        extras: Bundle?,
    ) {
        if (cancellationSignal?.isCanceled == true) {
            callback?.onLayoutCancelled()
            return
        }
        val info = PrintDocumentInfo.Builder(name)
            .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
            .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
            .build()
        callback?.onLayoutFinished(info, true)
    }

    override fun onWrite(
        pages: Array<out PageRange>?,
        destination: ParcelFileDescriptor?,
        cancellationSignal: CancellationSignal?,
        callback: WriteResultCallback?,
    ) {
        try {
            val target = destination ?: throw IllegalStateException("No print destination")
            FileInputStream(file).use { input ->
                FileOutputStream(target.fileDescriptor).use { output -> input.copyTo(output) }
            }
            callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
        } catch (e: Exception) {
            callback?.onWriteFailed(e.message)
        }
    }

    override fun onFinish() {
        if (deleteOnFinish) file.delete()
    }

    companion object {
        fun print(context: Context, file: File, jobName: String) {
            val manager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
            manager.print(jobName, PdfPrintAdapter(file, jobName, deleteOnFinish = false), null)
        }

        fun printWithOptions(
            context: Context,
            pdfEngine: PdfEngine,
            sourceFile: File,
            jobName: String,
            options: PrintPrepOptions,
            password: String? = null,
        ) {
            val needsTransform = options.pageRangeText.isNotBlank() ||
                options.parity != PrintParity.All ||
                options.reverseOrder

            if (!needsTransform) {
                print(context, sourceFile, jobName)
                return
            }

            val total = pdfEngine.pageCount(sourceFile, password)
            val baseIndexes = if (options.pageRangeText.isBlank()) {
                (0 until total).toList()
            } else {
                val ranges = PageRanges.parse(options.pageRangeText, total)
                    ?: throw IllegalArgumentException("Invalid page range (1–$total).")
                PageRanges.indexes(ranges)
            }

            val parityFiltered = when (options.parity) {
                PrintParity.All -> baseIndexes
                PrintParity.Odd -> baseIndexes.filter { (it + 1) % 2 == 1 }
                PrintParity.Even -> baseIndexes.filter { (it + 1) % 2 == 0 }
            }
            require(parityFiltered.isNotEmpty()) { "No pages match the selected print filter." }

            val finalOrder = if (options.reverseOrder) parityFiltered.reversed() else parityFiltered
            val spool = File(context.cacheDir, "print_spool_${System.nanoTime()}.pdf")
            pdfEngine.rearrange(sourceFile, spool, finalOrder, password = password)

            val manager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
            manager.print(jobName, PdfPrintAdapter(spool, jobName, deleteOnFinish = true), null)
        }
    }
}
