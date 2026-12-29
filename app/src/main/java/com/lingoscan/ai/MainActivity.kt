package com.lingoscan.ai

import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.google.mlkit.nl.translate.*
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); setContent { LingoScanApp() } }
}

private data class Entry(val from: String, val to: String, val source: String, val result: String)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LingoScanApp() {
    val context = LocalContext.current
    val allCodes = remember { TranslateLanguage.getAllLanguages().sorted() }
    val langName: (String) -> String = { code -> Locale.forLanguageTag(code).getDisplayName(Locale.getDefault()).replaceFirstChar { it.uppercase() } }
    var sourceLang by remember { mutableStateOf("auto") }
    var targetLang by remember { mutableStateOf("en") }
    var sourceText by remember { mutableStateOf("") }
    var translated by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var showHistory by remember { mutableStateOf(false) }
    val prefs = remember { context.getSharedPreferences("lingoscan_history", android.content.Context.MODE_PRIVATE) }
    var history by remember {
        mutableStateOf(try {
            val arr = JSONArray(prefs.getString("items", "[]"))
            (0 until arr.length()).map { i -> arr.getJSONObject(i).let { Entry(it.getString("from"), it.getString("to"), it.getString("source"), it.getString("result")) } }
        } catch (_: Exception) { emptyList() })
    }
    var sourceMenu by remember { mutableStateOf(false) }
    var targetMenu by remember { mutableStateOf(false) }
    var tts by remember { mutableStateOf<TextToSpeech?>(null) }

    DisposableEffect(Unit) {
        tts = TextToSpeech(context) { }
        onDispose { tts?.shutdown() }
    }

    fun runOcr(image: InputImage) {
        busy = true
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS).process(image)
            .addOnSuccessListener { result -> sourceText = result.text; translated = ""; if (result.text.isBlank()) Toast.makeText(context, "Teks tidak ditemukan", Toast.LENGTH_SHORT).show() }
            .addOnFailureListener { Toast.makeText(context, it.localizedMessage ?: "OCR gagal", Toast.LENGTH_LONG).show() }
            .addOnCompleteListener { busy = false }
    }

    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bitmap ->
        if (bitmap != null) runOcr(InputImage.fromBitmap(bitmap, 0))
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) try { runOcr(InputImage.fromFilePath(context, uri)) } catch (e: Exception) { Toast.makeText(context, "Gagal membaca gambar", Toast.LENGTH_SHORT).show() }
    }
    val speech = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (!spoken.isNullOrBlank()) sourceText = spoken
    }

    fun translate() {
        if (sourceText.isBlank()) { Toast.makeText(context, "Masukkan atau scan teks terlebih dahulu", Toast.LENGTH_SHORT).show(); return }
        busy = true
        fun startTranslation(sourceCode: String) {
            if (!allCodes.contains(sourceCode)) { busy = false; Toast.makeText(context, "Bahasa sumber belum didukung ML Kit", Toast.LENGTH_LONG).show(); return }
            val options = TranslatorOptions.Builder().setSourceLanguage(sourceCode).setTargetLanguage(targetLang).build()
            val translator = Translation.getClient(options)
            translator.downloadModelIfNeeded(DownloadConditions.Builder().build())
                .addOnSuccessListener {
                    translator.translate(sourceText).addOnSuccessListener { output ->
                        translated = output
                        val updated = (listOf(Entry(sourceCode, targetLang, sourceText, output)) + history).take(50)
                        history = updated
                        val arr = JSONArray()
                        updated.forEach { entry -> arr.put(JSONObject().put("from", entry.from).put("to", entry.to).put("source", entry.source).put("result", entry.result)) }
                        prefs.edit().putString("items", arr.toString()).apply()
                    }.addOnFailureListener { Toast.makeText(context, it.localizedMessage ?: "Terjemahan gagal", Toast.LENGTH_LONG).show() }
                        .addOnCompleteListener { busy = false; translator.close() }
                }.addOnFailureListener { busy = false; translator.close(); Toast.makeText(context, "Gagal mengunduh model bahasa. Periksa internet.", Toast.LENGTH_LONG).show() }
        }
        if (sourceLang == "auto") {
            LanguageIdentification.getClient().identifyLanguage(sourceText)
                .addOnSuccessListener { detected -> if (detected == "und") { busy = false; Toast.makeText(context, "Bahasa tidak dapat dikenali. Pilih bahasa sumber.", Toast.LENGTH_LONG).show() } else startTranslation(detected) }
                .addOnFailureListener { busy = false; Toast.makeText(context, "Deteksi bahasa gagal", Toast.LENGTH_LONG).show() }
        } else startTranslation(sourceLang)
    }

    MaterialTheme(colorScheme = lightColorScheme(primary = Color(0xFF315FEA), background = Color(0xFFF6F7FB), surface = Color.White)) {
        Scaffold(containerColor = Color(0xFFF6F7FB), topBar = {
            CenterAlignedTopAppBar(title = { Column(horizontalAlignment = Alignment.CenterHorizontally) { Text("LingoScan AI", fontWeight = FontWeight.Bold); Text("Translate • Scan • Speak", style = MaterialTheme.typography.labelSmall, color = Color.Gray) } }, actions = {
                IconButton(onClick = { showHistory = !showHistory }) { Icon(Icons.Default.History, "Riwayat") }
            })
        }) { padding ->
            if (showHistory) {
                Column(Modifier.padding(padding).padding(16.dp)) {
                    Text("Riwayat terjemahan", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(12.dp))
                    if (history.isEmpty()) Text("Belum ada riwayat", color = Color.Gray)
                    LazyColumn { items(history) { item -> Card(Modifier.fillMaxWidth().padding(vertical = 5.dp)) { Column(Modifier.padding(14.dp)) { Text("${item.from.uppercase()} → ${item.to.uppercase()}", color = Color(0xFF315FEA), fontWeight = FontWeight.SemiBold); Text(item.source); Spacer(Modifier.height(4.dp)); Text(item.result, fontWeight = FontWeight.Medium) } } } }
                }
            } else {
                Column(Modifier.padding(padding).padding(horizontal = 16.dp).fillMaxSize()) {
                    Text("Terjemahkan apa saja", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text("Scan tulisan atau ketik teks untuk memulai.", color = Color.Gray)
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Box(Modifier.weight(1f)) {
                            OutlinedButton(onClick = { sourceMenu = true }, modifier = Modifier.fillMaxWidth()) { Text(if (sourceLang == "auto") "Deteksi otomatis" else langName(sourceLang), maxLines = 1) }
                            DropdownMenu(expanded = sourceMenu, onDismissRequest = { sourceMenu = false }) {
                                DropdownMenuItem(text = { Text("Deteksi otomatis") }, onClick = { sourceLang = "auto"; sourceMenu = false })
                                allCodes.forEach { code -> DropdownMenuItem(text = { Text(langName(code)) }, onClick = { sourceLang = code; sourceMenu = false }) }
                            }
                        }
                        Text("→", Modifier.align(Alignment.CenterVertically), color = Color.Gray)
                        Box(Modifier.weight(1f)) {
                            OutlinedButton(onClick = { targetMenu = true }, modifier = Modifier.fillMaxWidth()) { Text(langName(targetLang), maxLines = 1) }
                            DropdownMenu(expanded = targetMenu, onDismissRequest = { targetMenu = false }) {
                                allCodes.forEach { code -> DropdownMenuItem(text = { Text(langName(code)) }, onClick = { targetLang = code; targetMenu = false }) }
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(onClick = { camera.launch(null) }, modifier = Modifier.weight(1f)) { Icon(Icons.Default.CameraAlt, null); Spacer(Modifier.width(5.dp)); Text("Kamera") }
                        FilledTonalButton(onClick = { gallery.launch("image/*") }, modifier = Modifier.weight(1f)) { Icon(Icons.Default.Image, null); Spacer(Modifier.width(5.dp)); Text("Galeri") }
                        FilledTonalButton(onClick = {
                            if (SpeechRecognizer.isRecognitionAvailable(context)) {
                                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply { putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM); putExtra(RecognizerIntent.EXTRA_PROMPT, "Ucapkan teks") }
                                speech.launch(intent)
                            } else Toast.makeText(context, "Pengenalan suara tidak tersedia", Toast.LENGTH_SHORT).show()
                        }) { Icon(Icons.Default.Mic, null) }
                    }
                    Spacer(Modifier.height(12.dp))
                    Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                        Column(Modifier.padding(14.dp)) {
                            Text("TEKS ASLI", color = Color.Gray, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            OutlinedTextField(value = sourceText, onValueChange = { sourceText = it }, modifier = Modifier.fillMaxWidth().heightIn(min = 145.dp), placeholder = { Text("Ketik teks atau scan dari gambar…") })
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { TextButton(onClick = { sourceText = ""; translated = "" }) { Text("Hapus") } }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = { translate() }, enabled = !busy, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(14.dp)) {
                        if (busy) { CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp); Spacer(Modifier.width(8.dp)); Text("Memproses…") } else Text("Terjemahkan", fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(12.dp))
                    Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFFEFF3FF))) {
                        Column(Modifier.padding(14.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("HASIL TERJEMAHAN", color = Color(0xFF315FEA), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                Row { IconButton(onClick = { if (translated.isNotBlank()) { val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager; cm.setPrimaryClip(android.content.ClipData.newPlainText("Translation", translated)); Toast.makeText(context, "Disalin", Toast.LENGTH_SHORT).show() } }) { Icon(Icons.Default.ContentCopy, "Salin") }; IconButton(onClick = { if (translated.isNotBlank()) tts?.speak(translated, TextToSpeech.QUEUE_FLUSH, null, "lingoscan") }) { Icon(Icons.Default.VolumeUp, "Dengarkan") } }
                            }
                            Text(if (translated.isBlank()) "Hasil terjemahan akan muncul di sini." else translated, color = if (translated.isBlank()) Color.Gray else Color(0xFF172033), style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Bahasa dan OCR mengikuti dukungan model ML Kit. Model bahasa diunduh saat pertama kali digunakan.", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                }
            }
        }
    }
}
