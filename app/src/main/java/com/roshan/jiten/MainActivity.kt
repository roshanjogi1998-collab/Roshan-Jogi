package com.roshan.jiten

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import java.util.Locale

class MainActivity : AppCompatActivity(), TextToSpeech.OnInitListener {

    private lateinit var statusText: TextView
    private lateinit var tts: TextToSpeech
    private var isFlashOn = false

    private val speechLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK && result.data != null) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val command = matches?.firstOrNull()?.lowercase(Locale.getDefault()) ?: ""
            statusText.text = "आपने बोला: $command"
            handleCommand(command)
        }
    }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val micGranted = permissions[Manifest.permission.RECORD_AUDIO] ?: false
        if (micGranted) {
            startListening()
        } else {
            Toast.makeText(this, "माइक की परमिशन ज़रूरी है", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        tts = TextToSpeech(this, this)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(48, 48, 48, 48)
        }

        statusText = TextView(this).apply {
            text = "Jiten Assistant तैयार है!\nनीचे बटन दबाकर कमांड बोलें।"
            textSize = 18f
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 48)
        }

        val micButton = Button(this).apply {
            text = "बोलें (Start Jarvis)"
            textSize = 18f
            setOnClickListener { checkPermissionsAndListen() }
        }

        layout.addView(statusText)
        layout.addView(micButton)
        setContentView(layout)
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts.language = Locale("hi", "IN")
        }
    }

    private fun checkPermissionsAndListen() {
        val micGranted = ContextCompat.checkSelfPermission(
            this, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        val camGranted = ContextCompat.checkSelfPermission(
            this, Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED

        if (micGranted && camGranted) {
            startListening()
        } else {
            permissionLauncher.launch(
                arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA)
            )
        }
    }

    private fun startListening() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "रोशन सर, हुक्म करें...")
        }
        try {
            speechLauncher.launch(intent)
        } catch (e: Exception) {
            Toast.makeText(this, "आपका फ़ोन वॉइस रिकग्निशन सपोर्ट नहीं कर रहा", Toast.LENGTH_SHORT).show()
        }
    }

    private fun handleCommand(cmd: String) {
        when {
            cmd.contains("youtube") || cmd.contains("यूट्यूब") -> {
                speak("यूट्यूब खोल रहा हूँ रोशन सर")
                openApp("com.google.android.youtube", "https://www.youtube.com")
            }
            cmd.contains("whatsapp") || cmd.contains("व्हाट्सएप") || cmd.contains("वाट्सएप") -> {
                speak("व्हाट्सएप खोल रहा हूँ रोशन सर")
                openApp("com.whatsapp", "https://web.whatsapp.com")
            }
            cmd.contains("facebook") || cmd.contains("फेसबुक") -> {
                speak("फेसबुक खोल रहा हूँ रोशन सर")
                openApp("com.facebook.katana", "https://www.facebook.com")
            }
            cmd.contains("google") || cmd.contains("गूगल") -> {
                speak("गूगल खोल रहा हूँ रोशन सर")
                openApp("com.google.android.googlequicksearchbox", "https://www.google.com")
            }
            (cmd.contains("flash") || cmd.contains("torch") || cmd.contains("फ़्लैश") || cmd.contains("टॉर्च") || cmd.contains("लाइट")) &&
            (cmd.contains("on") || cmd.contains("चालू") || cmd.contains("ऑन") || cmd.contains("जला")) -> {
                toggleFlashlight(true)
            }
            (cmd.contains("flash") || cmd.contains("torch") || cmd.contains("फ़्लैश") || cmd.contains("टॉर्च") || cmd.contains("लाइट")) &&
            (cmd.contains("off") || cmd.contains("बंद") || cmd.contains("ऑफ़") || cmd.contains("ऑफ")) -> {
                toggleFlashlight(false)
            }
            else -> {
                speak("माफ़ कीजिए रोशन सर, यह कमांड समझ नहीं आया।")
                statusText.text = "समझ नहीं आया: $cmd\n(बोलें: YouTube खोलो, WhatsApp खोलो, टॉर्च चालू करो)"
            }
        }
    }

    private fun openApp(packageName: String, fallbackUrl: String) {
        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)
        if (launchIntent != null) {
            startActivity(launchIntent)
        } else {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(fallbackUrl)))
        }
    }

    private fun toggleFlashlight(turnOn: Boolean) {
        val cameraManager = getSystemService(Context.CAMERA_SERVICE) as CameraManager
        try {
            val cameraId = cameraManager.cameraIdList[0]
            cameraManager.setTorchMode(cameraId, turnOn)
            isFlashOn = turnOn
            if (turnOn) {
                speak("टॉर्च चालू कर दी है रोशन सर")
                statusText.text = "फ़्लैशलाइट: ON"
            } else {
                speak("टॉर्च बंद कर दी है रोशन सर")
                statusText.text = "फ़्लैशलाइट: OFF"
            }
        } catch (e: CameraAccessException) {
            speak("फ़्लैशलाइट कंट्रोल नहीं हो पाई")
            Toast.makeText(this, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun speak(text: String) {
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, null)
    }

    override fun onDestroy() {
        if (::tts.isInitialized) {
            tts.stop()
            tts.shutdown()
        }
        super.onDestroy()
    }
}
