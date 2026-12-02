package com.rafi.assistant

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.hardware.camera2.CameraManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : AppCompatActivity(), TextToSpeech.OnInitListener {

    private lateinit var chatLayout: LinearLayout
    private lateinit var scrollView: ScrollView
    private lateinit var inputBox: EditText
    private lateinit var tts: TextToSpeech
    private var speechRecognizer: SpeechRecognizer? = null
    private var isTorchOn = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Request Mic & Camera permissions
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA), 101)
        }

        tts = TextToSpeech(this, this)

        // Main Screen UI
        val rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#121212"))
            setPadding(24, 48, 24, 24)
        }

        val headerText = TextView(this).apply {
            text = "Rafi's Assistant (Offline)"
            textSize = 22f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#00E676"))
            gravity = Gravity.CENTER
            setPadding(0, 16, 0, 24)
        }
        rootLayout.addView(headerText)

        scrollView = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        chatLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        scrollView.addView(chatLayout)
        rootLayout.addView(scrollView)

        // Bottom Input Bar
        val bottomBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 16, 0, 8)
            gravity = Gravity.CENTER_VERTICAL
        }

        inputBox = EditText(this).apply {
            hint = "Ask Rafi's Assistant..."
            setHintTextColor(Color.GRAY)
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#1E1E1E"))
            setPadding(32, 24, 32, 24)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        val sendBtn = Button(this).apply {
            text = "Send"
            setBackgroundColor(Color.parseColor("#00E676"))
            setTextColor(Color.BLACK)
            setOnClickListener {
                val query = inputBox.text.toString().trim()
                if (query.isNotEmpty()) {
                    inputBox.text.clear()
                    handleUserQuery(query)
                }
            }
        }

        val micBtn = Button(this).apply {
            text = "🎤"
            textSize = 18f
            setBackgroundColor(Color.parseColor("#2979FF"))
            setTextColor(Color.WHITE)
            setOnClickListener { startVoiceListening() }
        }

        bottomBar.addView(inputBox)
        bottomBar.addView(sendBtn)
        bottomBar.addView(micBtn)
        rootLayout.addView(bottomBar)

        setContentView(rootLayout)

        addMessage("Assistant", "আসসালামু আলাইকুম রাফি! আমি আপনার অফলাইন পার্সোনাল অ্যাসিস্ট্যান্ট। আমি কীভাবে সাহায্য করতে পারি?")
    }

    private fun handleUserQuery(query: String) {
        addMessage("You", query)
        val q = query.lowercase(Locale.getDefault())
        val prefs = getSharedPreferences("RafiNotes", Context.MODE_PRIVATE)

        val reply = when {
            q.contains("hello") || q.contains("hi") || q.contains("salam") || q.contains("হ্যালো") ->
                "হ্যালো রাফি! বলুন কী করতে হবে?"

            q.contains("who are you") || q.contains("your name") || q.contains("তুমি কে") ->
                "আমি রাফিস অ্যাসিস্ট্যান্ট (Rafi's Assistant), আপনার ব্যক্তিগত অফলাইন সহকারী।"

            q.contains("time") || q.contains("সময়") || q.contains("কয়টা বাজে") -> {
                val time = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())
                "এখন সময় $time"
            }

            q.contains("date") || q.contains("তারিখ") || q.contains("আজ কি বার") -> {
                val date = SimpleDateFormat("EEEE, dd MMMM yyyy", Locale.getDefault()).format(Date())
                "আজকের তারিখ হলো $date"
            }

            q.contains("torch on") || q.contains("flashlight on") || q.contains("লাইট জ্বালাও") || q.contains("টর্চ অন") -> {
                toggleTorch(true)
                "ফোনের টর্চলাইট অন করা হয়েছে।"
            }

            q.contains("torch off") || q.contains("flashlight off") || q.contains("লাইট বন্ধ") || q.contains("টর্চ অফ") -> {
                toggleTorch(false)
                "টর্চলাইট বন্ধ করা হয়েছে।"
            }

            q.startsWith("note ") || q.startsWith("save ") -> {
                val noteText = query.substringAfter(" ").trim()
                val oldNotes = prefs.getString("notes", "") ?: ""
                val updated = if (oldNotes.isEmpty()) "• $noteText" else "$oldNotes\n• $noteText"
                prefs.edit().putString("notes", updated).apply()
                "নোটটি অফলাইনে সেভ করা হয়েছে: $noteText"
            }

            q.contains("show notes") || q.contains("my notes") || q.contains("নোট দেখাও") -> {
                val saved = prefs.getString("notes", "") ?: ""
                if (saved.isEmpty()) "আপনার কোনো সেভ করা নোট নেই।" else "আপনার সেভ করা নোটগুলো:\n$saved"
            }

            q.contains("clear notes") || q.contains("নোট মুছো") -> {
                prefs.edit().remove("notes").apply()
                "সব নোট মুছে ফেলা হয়েছে।"
            }

            else -> "আমি অফলাইনে আছি। আপনি আমাকে সময়, তারিখ, টর্চ অন/অফ করতে অথবা 'Note লিখে' কোনো তথ্য সেভ করতে বলতে পারেন।"
        }

        addMessage("Assistant", reply)
        speakOut(reply)
    }

    private fun toggleTorch(status: Boolean) {
        try {
            val cameraManager = getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameraId = cameraManager.cameraIdList[0]
            cameraManager.setTorchMode(cameraId, status)
            isTorchOn = status
        } catch (e: Exception) {
            addMessage("System", "টর্চলাইট চালু করা সম্ভব হয়নি।")
        }
    }

    private fun startVoiceListening() {
        if (speechRecognizer == null) {
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this)
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        }
        speechRecognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { Toast.makeText(applicationContext, "শুনছি...", Toast.LENGTH_SHORT).show() }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onError(error: Int) { Toast.makeText(applicationContext, "আবার চেষ্টা করুন", Toast.LENGTH_SHORT).show() }
            override fun onResults(results: Bundle?) {
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                if (!matches.isNullOrEmpty()) {
                    handleUserQuery(matches[0])
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        speechRecognizer?.startListening(intent)
    }

    private fun addMessage(sender: String, text: String) {
        val msgView = TextView(this).apply {
            this.text = "$sender:\n$text"
            textSize = 16f
            setPadding(24, 18, 24, 18)
            val params = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            params.setMargins(0, 8, 0, 8)
            layoutParams = params
            if (sender == "You") {
                setBackgroundColor(Color.parseColor("#263238"))
                setTextColor(Color.WHITE)
            } else {
                setBackgroundColor(Color.parseColor("#1B5E20"))
                setTextColor(Color.WHITE)
            }
        }
        chatLayout.addView(msgView)
        scrollView.post { scrollView.fullScroll(ScrollView.FOCUS_DOWN) }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts.language = Locale.US
        }
    }

    private fun speakOut(text: String) {
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "")
    }

    override fun onDestroy() {
        tts.stop()
        tts.shutdown()
        speechRecognizer?.destroy()
        super.onDestroy()
    }
}
