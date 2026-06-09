package com.example.ocrchecker.repository

import android.content.Context
import android.net.Uri
import com.example.ocrchecker.model.OcrResult
import com.example.ocrchecker.util.PdfHelper

class PdfRepository(private val context: Context) {

    fun extractTextFromPdf(uri: Uri): OcrResult {
        return try {
            val text = PdfHelper.extractText(context, uri)
            if (text.isNotBlank()) OcrResult.Success(text.trim())
            else OcrResult.Empty
        } catch (e: Exception) {
            OcrResult.Error(e.message ?: "Unknown PDF error")
        }
    }
}