package com.example.ocrchecker.repository

import android.content.Context
import android.net.Uri
import com.example.ocrchecker.model.OcrResult
import com.example.ocrchecker.util.OcrHelper

class OcrRepository(context: Context) {

    private val ocrHelper = OcrHelper(context)

    suspend fun extractTextFromImage(
        uri: Uri,
        onProgress: ((String) -> Unit)? = null
    ): OcrResult {
        return try {
            val text = ocrHelper.extractText(uri, onProgress)
            if (text.isNotBlank()) OcrResult.Success(text.trim())
            else OcrResult.Empty
        } catch (e: Exception) {
            OcrResult.Error(e.message ?: "Unknown OCR error")
        }
    }

    fun close() = ocrHelper.close()
}