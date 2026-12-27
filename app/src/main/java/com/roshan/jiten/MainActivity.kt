package com.roshan.jiten

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import java.util.Locale

class MainActivity : AppCompatActivity(), TextToSpeech.OnInitListener {

    private lateinit var statusText: TextView
    private lateinit var commandText: TextView
    private var tts: TextToSpeech? = null
    private var ttsReady = false

    private val audioPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                startVoiceListening()
            } else {
                updateStatus("माइक की परमिशन ज़रूरी है।")
            }
        }

    private val speechLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == RESULT_OK) {
                val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                val spoken = matches?.firstOrNull()?.trim().orEmpty()
                if (spoken.isNotEmpty()) {
                    commandText.text = "आपने कहा: $spoken"
                    handleCommand(spoken)
                }
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)

        val scrollView = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#121212"))
        }

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(48, 80, 48, 80)
        }

        val title = TextView(this).apply {
            text = "Jiten Assistant"
            textSize = 26f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }

        statusText = TextView(this).apply {
            text = "तैयार है। नीचे बटन दबाकर बोलें।"
            textSize = 16f
            setTextColor(Color.parseColor("#CCCCCC"))
            gravity = Gravity.CENTER
            setPadding(0, 32, 0, 24)
        }

        commandText = TextView(this).apply {
            text = ""
            textSize = 18f
            setTextColor(Color.parseColor("#4FC3F7"))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 48)
        }

        val micButton = Button(this).apply {
            text = "बोलकर कमांड दें"
            textSize = 18f
            setPadding(40, 32, 40, 32)
            setOnClickListener { checkPermissionAndListen() }
        }

        val accessibilityButton = Button(this).apply {
            text = "Accessibility सेटिंग खोलें"
            textSize = 15f
            setPadding(32, 24, 32, 24)
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        }

        val space = TextView(this).apply {
            height = 36
        }

        layout.addView(title)
        layout.addView(statusText)
        layout.addView(commandText)
        layout.addView(micButton)
        layout.addView(space)
        layout.addView(accessibilityButton)
        scrollView.addView(layout)
        setContentView(scrollView)
    }

    override fun onResume() {
        super.onResume()
        val serviceActive = JitenAccessibilityService.instance != null
        statusText.text = if (serviceActive) {
            "Accessibility चालू है। कमांड देने के लिए तैयार।"
        } else {
            "नोट: पूरा कंट्रोल पाने के लिए Accessibility चालू करें।"
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val hi = Locale("hi", "IN")
            val result = tts?.setLanguage(hi)
            ttsReady = result != TextToSpeech.LANG_MISSING_DATA &&
                result != TextToSpeech.LANG_NOT_SUPPORTED
        }
    }

    private fun checkPermissionAndListen() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
            == PackageManager.PERMISSION_GRANTED
        ) {
            startVoiceListening()
        } else {
            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    private fun startVoiceListening() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "कमांड बोलें (जैसे: YouTube खोलो)")
        }
        try {
            speechLauncher.launch(intent)
        } catch (e: Exception) {
            updateStatus("वॉइस रिकग्निशन उपलब्ध नहीं है।")
        }
    }

    private fun handleCommand(rawText: String) {
        val lower = rawText.lowercase(Locale.getDefault())
        val service = JitenAccessibilityService.instance

        when {
            lower.contains("home") || lower.contains("होम") -> {
                if (service?.pressHome() == true) speakAndShow("होम स्क्रीन पर आ गए।")
                else updateStatus("पहले Accessibility चालू करें।")
            }
            lower.contains("back") || lower.contains("वापस") || lower.contains("बैक") -> {
                if (service?.pressBack() == true) speakAndShow("वापस आ गए।")
                else updateStatus("पहले Accessibility चालू करें।")
            }
            lower.contains("notification") || lower.contains("नोटिफिकेशन") -> {
                if (service?.openNotifications() == true) speakAndShow("नोटिफिकेशन खोल दिए।")
                else updateStatus("पहले Accessibility चालू करें।")
            }
            lower.contains("recent") || lower.contains("रीसेंट") -> {
                if (service?.openRecents() == true) speakAndShow("रीसेंट ऐप्स खोल दिए।")
                else updateStatus("पहले Accessibility चालू करें।")
            }
            else -> {
                val opened = tryOpenApp(lower)
                if (!opened) {
                    speakAndShow("यह ऐप या कमांड नहीं मिला: $rawText")
                }
            }
        }
    }

    private fun tryOpenApp(spokenLower: String): Boolean {
        val cleanQuery = spokenLower
            .replace("खोलो", "")
            .replace("ओपन", "")
            .replace("open", "")
            .replace("चालू करो", "")
            .trim()

        if (cleanQuery.isEmpty()) return false

        val pm = packageManager
        val apps = pm.getInstalledApplications(0)
        for (app in apps) {
            val label = pm.getApplicationLabel(app).toString().lowercase(Locale.getDefault())
            if (label.contains(cleanQuery) || cleanQuery.contains(label)) {
                val launchIntent = pm.getLaunchIntentForPackage(app.packageName)
                if (launchIntent != null) {
                    startActivity(launchIntent)
                    speakAndShow("$label खोल रहा हूँ।")
                    return true
                }
            }
        }
        return false
    }

    private fun speakAndShow(message: String) {
        updateStatus(message)
        if (ttsReady) {
            tts?.speak(message, TextToSpeech.QUEUE_FLUSH, null, null)
        }
    }

    private fun updateStatus(message: String) {
        statusText.text = message
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}
