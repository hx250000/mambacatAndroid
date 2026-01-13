package com.hx.mambacat2

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import android.widget.Button
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

class MainActivity : AppCompatActivity() {
    private lateinit var speechRecognizer: SpeechRecognizer
    private lateinit var textView: TextView
    private lateinit var button: Button
    private var partialText = StringBuilder()

    private var isListening = false            // 标记当前是否在识别
    private var finalText = ""                 // 保存最终识别文字

    private lateinit var statusText: TextView

    private val commandMap = mapOf(            // 指令到传输代码的映射
        "曼波" to 1,
        "曼巴" to 1,
        "唱歌" to 2,
        "停下" to 3
    )

    private val TAG="MainActivity"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)
//        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this)
        textView=findViewById(R.id.textView)
        button=findViewById(R.id.button)

        statusText = findViewById(R.id.statusText)

//        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
//            textView.text = "设备不支持语音识别"
//        }

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }
        requestPermission()
    }

    override fun onDestroy() {
        super.onDestroy()
        speechRecognizer.destroy()
    }

    private fun requestPermission() {
        val permission = Manifest.permission.RECORD_AUDIO
        if (ContextCompat.checkSelfPermission(this, permission)
            != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(this, arrayOf(permission), 1001)
        } else {
            initSpeechRecognizer()  // 权限已授予 → 初始化语音识别
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 1001) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                // 用户允许权限
                initSpeechRecognizer()
            } else {
                textView.text = "请允许录音权限才能使用语音识别"
                button.isEnabled = false  // 禁用按钮
            }
        }
    }

    private fun initSpeechRecognizer() {
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this)

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "zh-CN")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }

        speechRecognizer.setRecognitionListener(object : RecognitionListener {
            override fun onResults(results: Bundle?) {
                val data = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val result = data?.get(0) ?: ""
                val code=convertSpeechRecognitionToCode(result)
                textView.text = result
                finalText = result
                Log.d(TAG,"text:"+result+", code:"+code)
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val data = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                if (data != null && data.isNotEmpty()) {
                    partialText.clear()
                    partialText.append(data[0])
                    textView.text = partialText.toString()  // 实时更新
                }
            }

            override fun onError(error: Int) {
                val message = when(error) {
                    SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "网络超时"
                    SpeechRecognizer.ERROR_NETWORK -> "网络错误"
                    SpeechRecognizer.ERROR_AUDIO -> "音频错误"
                    SpeechRecognizer.ERROR_CLIENT -> "客户端错误"
                    SpeechRecognizer.ERROR_SERVER -> "服务端错误"
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "没有检测到语音"
                    SpeechRecognizer.ERROR_NO_MATCH -> "没有匹配到语音"
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "识别器忙"
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "缺少权限"
                    else -> "未知错误"
                }
                Log.e(TAG,error.toString()+":"+message)
                textView.text = "识别失败: $message"
            }

            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        // 按钮点击事件
        button.setOnClickListener {
            if (!isListening) {
                speechRecognizer.startListening(intent)
                button.text = "停止识别"
                statusText.text = "正在识别..."
                textView.text = ""
                isListening = true
            } else {
                speechRecognizer.stopListening()
                button.text = "开始识别"
                statusText.text = "识别已停止"
                isListening = false
            }
        }
    }

    private fun convertSpeechRecognitionToCode(text: String):Int{
        // 遍历 commandMap，找到匹配的文字返回对应编码
        commandMap.forEach { (key, value) ->
            if (text.contains(key)) return value
        }
        return -1 // 没匹配到
    }

}
//将识别到的文字转换成对应代码，通过mqtt发送给esp32