package dev.bedrockguard

import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.net.Uri
import android.graphics.Color
import android.widget.*
import java.util.zip.ZipInputStream

class MainActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var report: TextView
    private lateinit var scanButton: Button
    private val picker = 501

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(28, 36, 28, 24)
            setBackgroundColor(Color.rgb(12, 17, 26))
        }
        fun label(text: String, size: Float, color: Int = Color.WHITE) = TextView(this).apply {
            this.text = text; textSize = size; setTextColor(color)
        }
        root.addView(label("BEDROCKGUARD", 25f))
        root.addView(label("Minecraft Bedrock • Android scanner prototype", 13f, Color.LTGRAY))
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(18, 18, 18, 18)
            setBackgroundColor(Color.rgb(24, 32, 45))
        }
        status = label("READY • Waiting for a file", 16f, Color.rgb(117, 230, 172))
        card.addView(status)
        card.addView(label("Choose a local .mcpack, .mcaddon or .mcworld file. Scan runs on-device.", 14f, Color.LTGRAY))
        scanButton = Button(this).apply {
            text = "SELECT FILE & SCAN"
            setOnClickListener {
                val i = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    type = "*/*"; addCategory(Intent.CATEGORY_OPENABLE)
                }
                startActivityForResult(i, picker)
            }
        }
        card.addView(scanButton)
        root.addView(card)
        root.addView(label("SCAN REPORT", 18f).apply { setPadding(0,22,0,8) })
        report = label("No scan performed yet.", 14f, Color.rgb(220, 228, 238))
        root.addView(ScrollView(this).apply { addView(report) }, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(label("LOCAL ANALYSIS • No uploads • No verdict guarantees", 11f, Color.GRAY))
        setContentView(root)
    }

    @Deprecated("Use Activity Result APIs in production")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != picker || resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        scanButton.isEnabled = false
        status.text = "SCANNING • Inspecting selected archive"
        Thread {
            val result = analyze(uri)
            runOnUiThread {
                report.text = result
                status.text = if (result.contains("Potential indicators")) "REVIEW • Manual validation needed"
                    else "FINISHED • No basic indicators (not a clean verdict)"
                scanButton.isEnabled = true
            }
        }.start()
    }

    private fun analyze(uri: Uri): String {
        val indicators = listOf("inject", "aimbot", "reach", "kill aura", "autoclick", "velocity", "triggerbot", "xray")
        val hits = linkedSetOf<String>()
        var count = 0
        var totalBytes = 0L
        try {
            contentResolver.openInputStream(uri).use { stream ->
                if (stream == null) return "ERROR\nCould not open selected document."
                ZipInputStream(stream).use { zip ->
                    var e = zip.nextEntry
                    while (e != null && count < 4000) {
                        count++
                        val n = e.name
                        val low = n.lowercase()
                        if (indicators.any { low.contains(it.replace(" ", "")) || low.contains(it) })
                            hits.add("Archive path contains heuristic keyword: $n")
                        if (!e.isDirectory && (low.endsWith(".json") || low.endsWith(".js") || low.endsWith(".txt") || low.endsWith(".lang"))) {
                            val data = zip.readBounded(128 * 1024)
                            totalBytes += data.size
                            val text = data.toString(Charsets.UTF_8).lowercase()
                            indicators.filter { text.contains(it) }.distinct().forEach { hits.add("Keyword '$it' in $n") }
                        }
                        zip.closeEntry()
                        e = zip.nextEntry
                    }
                }
            }
        } catch (ex: Exception) {
            return "SCAN ERROR\nCould not parse ZIP archive.\n${ex.javaClass.simpleName}: ${ex.message ?: "unknown error"}"
        }
        return buildString {
            append("RESULT SUMMARY\nArchive entries inspected: $count\nText bytes inspected: $totalBytes\n\n")
            if (hits.isEmpty()) append("No basic heuristic indicators found.\n")
            else append("Potential indicators (${hits.size}) — not proof:\n• ").append(hits.take(50).joinToString("\n• ")).append("\n")
            append("\nLIMITATIONS\nThis is a pack-file heuristic, not a RAM scanner. It cannot detect hidden Ghost Clients or inspect Minecraft process memory. Keyword hits may be false positives.")
        }
    }

    private fun ZipInputStream.readBounded(max: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val b = ByteArray(4096)
        var total = 0
        while (total < max) {
            val n = read(b, 0, minOf(b.size, max-total))
            if (n <= 0) break
            out.write(b, 0, n); total += n
        }
        return out.toByteArray()
    }
}
