package com.example.ocrchecker.util

import android.content.Context
import android.net.Uri
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper

object PdfHelper {

    fun extractText(context: Context, uri: Uri): String {
        PDFBoxResourceLoader.init(context)
        return try {
            val inputStream = context.contentResolver.openInputStream(uri)
                ?: return "Could not open PDF"
            val document = PDDocument.load(inputStream)
            val stripper = PDFTextStripper()
            val text = stripper.getText(document)
            document.close()
            text
        } catch (e: Exception) {
            e.printStackTrace()
            "Error reading PDF: ${e.message}"
        }
    }
}