package com.sweety.ai

import android.app.Activity
import android.os.Bundle
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import android.widget.*
import android.view.Gravity
import android.graphics.Color
import java.util.Locale

class MainActivity : Activity(), TextToSpeech.OnInitListener {

    private lateinit var subtitle: TextView
    private lateinit var tts: TextToSpeech
    private lateinit var languageSpinner: Spinner
    private lateinit var voiceSpinner: Spinner
    private lateinit var speedBar: SeekBar
    private lateinit var pitchBar: SeekBar

    private val micRequest = 101
    private val speechRequest = 102

    private val languages = listOf("हिंदी", "বাংলা", "English")
    private val languageTags = listOf("hi-IN", "bn-IN", "en-IN")

    private var availableVoices = listOf<Voice>()
    private var selectedLanguage = 0
    private var ttsReady = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences("SweetySettings", MODE_PRIVATE)
        selectedLanguage = prefs.getInt("language", 0).coerceIn(0, 2)

        tts = TextToSpeech(this, this)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(24, 24, 24, 24)
            setBackgroundColor(Color.rgb(5, 12, 30))
        }

        val scroll = ScrollView(this)
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(10, 10, 10, 10)
        }

        val title = TextView(this).apply {
            text = "SWEETY AI"
            textSize = 32f
            setTextColor(Color.CYAN)
            gravity = Gravity.CENTER
        }

        subtitle = TextView(this).apply {
            text = "Hello! I am Sweety."
            textSize = 17f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(8, 20, 8, 20)
        }

        val talkButton = Button(this).apply {
            text = "🎙️ TALK TO SWEETY"
            setOnClickListener { startVoiceAssistant() }
        }

        val settingsTitle = TextView(this).apply {
            text = "VOICE CONFIGURATION"
            textSize = 21f
            setTextColor(Color.CYAN)
            gravity = Gravity.CENTER
            setPadding(8, 30, 8, 15)
        }

        val languageLabel = makeLabel("Select Language")
        languageSpinner = Spinner(this)
        languageSpinner.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_dropdown_item,
            languages
        )
        languageSpinner.setSelection(selectedLanguage)

        val voiceLabel = makeLabel("Available Voices")
        voiceSpinner = Spinner(this)

        val speedLabel = makeLabel("Speech Speed")
        speedBar = SeekBar(this).apply {
            max = 100
            progress = prefs.getInt("speed", 50)
        }

        val pitchLabel = makeLabel("Voice Pitch")
        pitchBar = SeekBar(this).apply {
            max = 100
            progress = prefs.getInt("pitch", 50)
        }

        val previewButton = Button(this).apply {
            text = "▶ Preview Voice"
            setOnClickListener {
                if (ttsReady) {
                    applyVoiceSettings()
                    val preview = when (selectedLanguage) {
                        1 -> "নমস্কার! আমি সুইটি।"
                        2 -> "Hello! I am Sweety."
                        else -> "नमस्ते! मैं स्वीटी हूँ।"
                    }
                    tts.speak(
                        preview,
                        TextToSpeech.QUEUE_FLUSH,
                        null,
                        "sweety_preview"
                    )
                } else {
                    subtitle.text = "Voice engine is loading..."
                }
            }
        }

        val saveButton = Button(this).apply {
            text = "💾 SAVE VOICE SETTINGS"
            setOnClickListener {
                applyVoiceSettings()
                prefs.edit()
                    .putInt("language", selectedLanguage)
                    .putInt("speed", speedBar.progress)
                    .putInt("pitch", pitchBar.progress)
                    .putString(
                        "voice",
                        availableVoices.getOrNull(voiceSpinner.selectedItemPosition)?.name
                    )
                    .apply()

                Toast.makeText(
                    this@MainActivity,
                    "Voice settings saved!",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

        layout.addView(title)
        layout.addView(subtitle)
        layout.addView(talkButton)
        layout.addView(settingsTitle)
        layout.addView(languageLabel)
        layout.addView(languageSpinner)
        layout.addView(voiceLabel)
        layout.addView(voiceSpinner)
        layout.addView(speedLabel)
        layout.addView(speedBar)
        layout.addView(pitchLabel)
        layout.addView(pitchBar)
        layout.addView(previewButton)
        layout.addView(saveButton)

        scroll.addView(layout)
        root.addView(scroll)
        setContentView(root)

        languageSpinner.onItemSelectedListener =
            object : android.widget.AdapterView.OnItemSelectedListener {
                override fun onItemSelected(
                    parent: android.widget.AdapterView<*>?,
                    view: android.view.View?,
                    position: Int,
                    id: Long
                ) {
                    selectedLanguage = position
                    if (ttsReady) loadVoices()
                }

                override fun onNothingSelected(
                    parent: android.widget.AdapterView<*>?
                ) {}
            }
    }

    private fun makeLabel(value: String): TextView {
        return TextView(this).apply {
            text = value
            textSize = 16f
            setTextColor(Color.WHITE)
            setPadding(4, 15, 4, 5)
        }
    }

    private fun loadVoices() {
        if (!ttsReady) return

        val language = Locale.forLanguageTag(
            languageTags[selectedLanguage]
        )

        val result = tts.setLanguage(language)

        availableVoices = (tts.voices ?: emptySet<Voice>())
            .filter { it.locale.language == language.language }
            .sortedBy { it.name }

        val voiceNames = if (availableVoices.isEmpty()) {
            listOf("Default system voice")
        } else {
            availableVoices.map { it.name }
        }

        voiceSpinner.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_dropdown_item,
            voiceNames
        )

        val savedVoice = getSharedPreferences(
            "SweetySettings",
            MODE_PRIVATE
        ).getString("voice", null)

        val savedIndex = availableVoices.indexOfFirst {
            it.name == savedVoice
        }

        if (savedIndex >= 0) {
            voiceSpinner.setSelection(savedIndex)
        }

        if (result == TextToSpeech.LANG_MISSING_DATA ||
            result == TextToSpeech.LANG_NOT_SUPPORTED) {
            subtitle.text = "Selected language is not supported by this voice engine."
        } else {
            subtitle.text = "Sweety is ready!"
        }

        applyVoiceSettings()
    }

    private fun applyVoiceSettings() {
        if (!ttsReady) return

        tts.setSpeechRate(0.5f + speedBar.progress / 100f)
        tts.setPitch(0.5f + pitchBar.progress / 100f)

        val voice = availableVoices.getOrNull(
            voiceSpinner.selectedItemPosition
        )

        if (voice != null) {
            try {
                tts.voice = voice
            } catch (_: Exception) {
                // Keep the current system voice if selection fails.
            }
        }
    }

    private fun startVoiceAssistant() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(
                arrayOf(Manifest.permission.RECORD_AUDIO),
                micRequest
            )
        } else {
            startListening()
        }
    }

    private fun startListening() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        intent.putExtra(
            RecognizerIntent.EXTRA_LANGUAGE_MODEL,
            RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
        )
        intent.putExtra(
            RecognizerIntent.EXTRA_LANGUAGE,
            languageTags[selectedLanguage]
        )
        intent.putExtra(
            RecognizerIntent.EXTRA_PROMPT,
            "Sweety is listening..."
        )

        try {
            startActivityForResult(intent, speechRequest)
        } catch (_: Exception) {
            subtitle.text = "Voice recognition is not available."
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(
            requestCode,
            permissions,
            grantResults
        )

        if (requestCode == micRequest &&
            grantResults.isNotEmpty() &&
            grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            startListening()
        } else if (requestCode == micRequest) {
            subtitle.text = "Microphone permission is needed."
        }
    }

    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?
    ) {
        super.onActivityResult(requestCode, resultCode, data)

        if (requestCode == speechRequest && resultCode == RESULT_OK) {
            val results = data?.getStringArrayListExtra(
                RecognizerIntent.EXTRA_RESULTS
            )
            val spokenText = results?.firstOrNull()

            if (!spokenText.isNullOrEmpty()) {
                subtitle.text = "You said: $spokenText"
                applyVoiceSettings()
                tts.speak(
                    spokenText,
                    TextToSpeech.QUEUE_FLUSH,
                    null,
                    "sweety_reply"
                )
            }
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            ttsReady = true
            loadVoices()
        } else {
            subtitle.text = "Text to Speech initialization failed."
        }
    }

    override fun onDestroy() {
        if (::tts.isInitialized) {
            tts.stop()
            tts.shutdown()
        }
        super.onDestroy()
    }
}
