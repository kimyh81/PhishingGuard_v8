package com.phishingguard

import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.phishingguard.databinding.ActivityIncomingCallBinding
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

class IncomingCallActivity : AppCompatActivity() {

    private lateinit var binding: ActivityIncomingCallBinding
    private var durationJob: Job? = null
    private var callStartMs = 0L
    private var isAnswered = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 잠금화면 위에 즉시 표시
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            )
        }

        binding = ActivityIncomingCallBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val number = intent.getStringExtra("caller_number") ?: "번호 없음"
        val triggerTime = intent.getLongExtra("trigger_time", System.currentTimeMillis())
        val isTest = intent.getBooleanExtra("is_test", false)
        val responseMs = System.currentTimeMillis() - triggerTime

        setupUI(number, responseMs, isTest)
        startBlinkAnimation()
    }

    private fun setupUI(number: String, responseMs: Long, isTest: Boolean) {
        binding.tvNumber.text = number
        binding.tvResponseTime.text = "⚡ 반응 시간: ${responseMs}ms"
        binding.tvLabel.text = if (isTest) "🧪 테스트 수신" else "📞 실제 전화 수신"
        binding.tvAnalyzing.text = "🔍 보이스피싱 분석 준비 중..."

        binding.btnAnswer.setOnClickListener { answerCall() }
        binding.btnDecline.setOnClickListener { declineCall() }
    }

    private fun startBlinkAnimation() {
        lifecycleScope.launch {
            while (!isAnswered) {
                binding.tvAnalyzing.alpha = 1f
                delay(700)
                binding.tvAnalyzing.alpha = 0.2f
                delay(500)
            }
        }
    }

    private fun answerCall() {
        isAnswered = true
        callStartMs = System.currentTimeMillis()

        binding.tvLabel.text = "✅ 통화 연결됨"
        binding.tvAnalyzing.text = "🎙 음성 분석 대기 중... (다음 단계에서 구현)"
        binding.tvAnalyzing.alpha = 1f
        binding.btnAnswer.visibility = android.view.View.GONE
        binding.btnDecline.text = "통화 종료"

        // 통화 시간 표시
        binding.tvDuration.visibility = android.view.View.VISIBLE
        durationJob = lifecycleScope.launch {
            while (true) {
                val sec = (System.currentTimeMillis() - callStartMs) / 1000
                runOnUiThread {
                    binding.tvDuration.text = String.format("%02d:%02d", sec / 60, sec % 60)
                }
                delay(1000)
            }
        }
    }

    private fun declineCall() {
        durationJob?.cancel()
        stopService(android.content.Intent(this, CallMonitorService::class.java))
        finish()
    }

    override fun onBackPressed() {
        declineCall()
    }

    override fun onDestroy() {
        super.onDestroy()
        durationJob?.cancel()
    }
}
