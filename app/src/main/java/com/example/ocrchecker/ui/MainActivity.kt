package com.example.ocrchecker.ui

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.speech.RecognizerIntent
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.cardview.widget.CardView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModelProvider
import com.example.ocrchecker.R
import com.example.ocrchecker.viewmodel.MainViewModel
import com.yalantis.ucrop.UCrop
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    // ── ViewModel ─────────────────────────────────────────────────────────────
    private lateinit var viewModel: MainViewModel

    // ── Views ─────────────────────────────────────────────────────────────────
    private lateinit var etExtractedText: EditText
    private lateinit var tvCorrectedText: TextView
    private lateinit var tvSuggestions: TextView
    private lateinit var cardResult: CardView
    private lateinit var progressBar: ProgressBar
    private lateinit var tvStatus: TextView

    // ── State ─────────────────────────────────────────────────────────────────
    private var cameraImageUri: Uri? = null

    companion object {
        private const val REQ_CAMERA_PERMISSION = 100
        private const val REQ_STORAGE_PERMISSION = 101
        private const val REQ_CAMERA = 200
        private const val REQ_GALLERY = 201
        private const val REQ_PDF = 202
        private const val REQ_SPEECH = 203
        private const val UCROP_REQUEST = 69
        private const val UCROP_ERROR = 96
    }

    // ── Lifecycle ─────────────────────────────────────────────────────────────

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        viewModel = ViewModelProvider(this)[MainViewModel::class.java]

        bindViews()
        setClickListeners()
        observeViewModel()
    }

    override fun onDestroy() {
        super.onDestroy()
        // ViewModel handles ocrRepository.close() in onCleared()
    }

    // ── View binding ──────────────────────────────────────────────────────────

    private fun bindViews() {
        etExtractedText = findViewById(R.id.etExtractedText)
        tvCorrectedText = findViewById(R.id.tvCorrectedText)
        tvSuggestions = findViewById(R.id.tvSuggestions)
        cardResult = findViewById(R.id.cardResult)
        progressBar = findViewById(R.id.progressBar)
        tvStatus = findViewById(R.id.tvStatus)
    }

    // ── Click listeners ───────────────────────────────────────────────────────

    private fun setClickListeners() {
        // Source buttons
        findViewById<Button>(R.id.btnCamera).setOnClickListener { checkCameraPermission() }
        findViewById<Button>(R.id.btnGallery).setOnClickListener { checkStoragePermission() }
        findViewById<Button>(R.id.btnPdf).setOnClickListener { openPdfPicker() }
        findViewById<Button>(R.id.btnCheck).setOnClickListener {
            viewModel.checkGrammar(etExtractedText.text.toString().trim())
        }

        // Input toolbar
        findViewById<ImageButton>(R.id.btnSpeech).setOnClickListener { startSpeechInput() }
        findViewById<ImageButton>(R.id.btnCopyInput).setOnClickListener { copyInputText() }
        findViewById<ImageButton>(R.id.btnShareInput).setOnClickListener { shareInputText() }
        findViewById<ImageButton>(R.id.btnDeleteInput).setOnClickListener { clearInputText() }

        // Result card
        findViewById<ImageButton>(R.id.btnCopy).setOnClickListener { copyResultText() }
        findViewById<ImageButton>(R.id.btnShareResult).setOnClickListener { shareResultText() }
        findViewById<ImageButton>(R.id.btnDeleteResult).setOnClickListener { viewModel.dismissResult() }
    }

    // ── Observers ─────────────────────────────────────────────────────────────

    private fun observeViewModel() {

        viewModel.extractedText.observe(this) { text ->
            etExtractedText.setText(text)
            etExtractedText.setSelection(text.length)
        }

        viewModel.correctedText.observe(this) { text ->
            tvCorrectedText.text = text
        }

        viewModel.suggestions.observe(this) { text ->
            tvSuggestions.text = text
            tvSuggestions.visibility = if (text.isNotEmpty()) View.VISIBLE else View.GONE
        }

        viewModel.isLoading.observe(this) { loading ->
            progressBar.visibility = if (loading) View.VISIBLE else View.GONE
        }

        viewModel.statusMessage.observe(this) { message ->
            tvStatus.text = message
        }

        viewModel.showResultCard.observe(this) { show ->
            cardResult.visibility = if (show) View.VISIBLE else View.GONE
            if (!show) {
                tvCorrectedText.text = ""
                tvSuggestions.text = ""
            }
        }

        viewModel.errorMessage.observe(this) { message ->
            if (message.isNotEmpty()) {
                Toast.makeText(this, message, Toast.LENGTH_LONG).show()
            }
        }
    }

    // ── Permissions ───────────────────────────────────────────────────────────

    private fun checkCameraPermission() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
            != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(
                this, arrayOf(Manifest.permission.CAMERA), REQ_CAMERA_PERMISSION
            )
        } else {
            openCamera()
        }
    }

    private fun checkStoragePermission() {
        val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
            Manifest.permission.READ_MEDIA_IMAGES
        else
            Manifest.permission.READ_EXTERNAL_STORAGE

        if (ContextCompat.checkSelfPermission(this, permission)
            != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(this, arrayOf(permission), REQ_STORAGE_PERMISSION)
        } else {
            openGallery()
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        when (requestCode) {
            REQ_CAMERA_PERMISSION ->
                if (grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) openCamera()
                else Toast.makeText(this, "Camera permission denied", Toast.LENGTH_SHORT).show()
            REQ_STORAGE_PERMISSION ->
                if (grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) openGallery()
                else Toast.makeText(this, "Storage permission denied", Toast.LENGTH_SHORT).show()
        }
    }

    // ── Intents ───────────────────────────────────────────────────────────────

    private fun openCamera() {
        val photoFile = createImageFile()
        cameraImageUri = FileProvider.getUriForFile(
            this, "${packageName}.fileprovider", photoFile
        )
        val intent = Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
            putExtra(MediaStore.EXTRA_OUTPUT, cameraImageUri)
        }
        startActivityForResult(intent, REQ_CAMERA)
    }

    private fun createImageFile(): File {
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val storageDir = getExternalFilesDir(Environment.DIRECTORY_PICTURES)
        return File.createTempFile("IMG_${timestamp}_", ".jpg", storageDir)
    }

    private fun openGallery() {
        val intent = Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
        intent.type = "image/*"
        startActivityForResult(intent, REQ_GALLERY)
    }

    private fun openPdfPicker() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/pdf"
        }
        startActivityForResult(intent, REQ_PDF)
    }

    private fun startSpeechInput() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak now…")
        }
        try {
            startActivityForResult(intent, REQ_SPEECH)
        } catch (e: Exception) {
            Toast.makeText(this, "Speech not available on this device", Toast.LENGTH_SHORT).show()
        }
    }

    // ── Activity result ───────────────────────────────────────────────────────

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK) return

        when (requestCode) {
            REQ_CAMERA -> {
                tvStatus.text = "Opening crop screen…"
                cameraImageUri?.let { launchCrop(it) }
            }
            REQ_GALLERY -> {
                tvStatus.text = "Opening crop screen…"
                data?.data?.let { launchCrop(it) }
            }
            REQ_PDF -> {
                data?.data?.let { viewModel.extractFromPdf(it) }
            }
            UCROP_REQUEST -> {
                val resultUri = UCrop.getOutput(data ?: return)
                if (resultUri != null) {
                    viewModel.runOcr(resultUri)
                } else {
                    tvStatus.text = "Crop failed — no output URI"
                }
            }
            UCROP_ERROR -> {
                val error = UCrop.getError(data ?: return)
                tvStatus.text = "Crop error: ${error?.message ?: "unknown"}"
            }
            REQ_SPEECH -> {
                val results = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                val spoken = results?.firstOrNull() ?: return
                val current = etExtractedText.text.toString()
                val updated = if (current.isEmpty()) spoken else "$current $spoken"
                etExtractedText.setText(updated)
                etExtractedText.setSelection(updated.length)
                tvStatus.text = "Speech captured ✓"
            }
        }
    }

    // ── uCrop ─────────────────────────────────────────────────────────────────

    private fun launchCrop(sourceUri: Uri) {
        val destFile = File(cacheDir, "cropped_${System.currentTimeMillis()}.jpg")
        val destUri = Uri.fromFile(destFile)
        UCrop.of(sourceUri, destUri)
            .withAspectRatio(0f, 0f)
            .withMaxResultSize(2048, 2048)
            .withOptions(UCrop.Options().apply {
                setCompressionQuality(90)
                setFreeStyleCropEnabled(true)
            })
            .start(this)
    }

    // ── Clipboard / Share actions ─────────────────────────────────────────────

    private fun copyInputText() {
        val text = etExtractedText.text.toString()
        if (text.isEmpty()) {
            Toast.makeText(this, "Nothing to copy", Toast.LENGTH_SHORT).show()
            return
        }
        copyToClipboard("Extracted Text", text)
        Toast.makeText(this, "Copied!", Toast.LENGTH_SHORT).show()
    }

    private fun shareInputText() {
        val text = etExtractedText.text.toString()
        if (text.isEmpty()) {
            Toast.makeText(this, "Nothing to share", Toast.LENGTH_SHORT).show()
            return
        }
        shareText(text)
    }

    private fun clearInputText() {
        if (etExtractedText.text.isEmpty()) return
        etExtractedText.setText("")
        tvStatus.text = "Text cleared"
    }

    private fun copyResultText() {
        val text = tvCorrectedText.text.toString()
        if (text.isEmpty()) return
        copyToClipboard("Corrected Text", text)
        Toast.makeText(this, "Copied!", Toast.LENGTH_SHORT).show()
    }

    private fun shareResultText() {
        val text = tvCorrectedText.text.toString()
        if (text.isEmpty()) return
        shareText(text)
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private fun copyToClipboard(label: String, text: String) {
        val clipboard = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    private fun shareText(text: String) {
        startActivity(
            Intent.createChooser(
                Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, text)
                }, "Share via"
            )
        )
    }
}