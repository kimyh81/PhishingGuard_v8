package com.phishingguard

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.phishingguard.databinding.ActivityMainBinding
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private val logBuilder = StringBuilder()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setupButtons()
        checkAndRequestPermissions()
        addLog("✅ 앱 시작됨 (v8 — 삼성 전용 방식)")
    }

    private fun setupButtons() {

        // ① 전화 권한 허용
        binding.btnRequestPermission.setOnClickListener {
            checkAndRequestPermissions()
        }

        // ② 배터리 최적화 해제
        binding.btnBattery.setOnClickListener {
            try {
                val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                    data = Uri.parse("package:$packageName")
                }
                startActivity(intent)
                addLog("⚡ 배터리 최적화 설정 열림")
            } catch (e: Exception) {
                try {
                    startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                } catch (e2: Exception) {
                    addLog("❌ 설정 열기 실패")
                }
            }
        }

        // ③ 다른 앱 위에 표시 권한 (삼성 전용 핵심 설정)
        binding.btnOverlay.setOnClickListener {
            try {
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
                startActivity(intent)
                addLog("🪟 다른 앱 위에 표시 설정 열림 — 허용 선택")
            } catch (e: Exception) {
                addLog("❌ 설정 열기 실패: ${e.message}")
            }
        }

        // ④ 앱 상세 설정
        binding.btnAppSettings.setOnClickListener {
            try {
                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.parse("package:$packageName")
                }
                startActivity(intent)
                addLog("⚙️ 앱 상세 설정 열림 — 배터리: 제한 없음 선택")
            } catch (e: Exception) {
                addLog("❌ 설정 열기 실패")
            }
        }

        // 수동 테스트
        binding.btnTestCall.setOnClickListener {
            addLog("🧪 수동 테스트 실행")
            val intent = Intent(this, IncomingCallActivity::class.java).apply {
                putExtra("caller_number", "010-0000-0000 (테스트)")
                putExtra("trigger_time", System.currentTimeMillis())
                putExtra("is_test", true)
            }
            startActivity(intent)
        }

        binding.btnClearLog.setOnClickListener {
            logBuilder.clear()
            binding.tvLog.text = ""
            addLog("🗑 로그 초기화")
        }
    }

    private fun checkAndRequestPermissions() {
        val permissions = mutableListOf(
            Manifest.permission.READ_PHONE_STATE
        ).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        val denied = permissions.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (denied.isNotEmpty()) {
            ActivityCompat.requestPermissions(this, denied.toTypedArray(), 100)
        } else {
            updateStatus()
            startMonitorService()
        }
    }

    private fun startMonitorService() {
        try {
            val intent = Intent(this, CallMonitorService::class.java).apply {
                putExtra("state", "boot")
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(intent)
            } else {
                startService(intent)
            }
            addLog("🛡 감지 서비스 시작됨")
        } catch (e: Exception) {
            addLog("⚠️ 서비스 시작 실패: ${e.message}")
        }
    }

    private fun updateStatus() {
        val phoneGranted = ContextCompat.checkSelfPermission(
            this, Manifest.permission.READ_PHONE_STATE
        ) == PackageManager.PERMISSION_GRANTED

        val pm = getSystemService(POWER_SERVICE) as PowerManager
        val batteryOk = pm.isIgnoringBatteryOptimizations(packageName)

        val overlayOk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Settings.canDrawOverlays(this)
        } else true

        if (phoneGranted && batteryOk && overlayOk) {
            binding.tvPermissionStatus.text = "✅ 모든 설정 완료 — 전화 수신 시 자동 감지"
            binding.tvPermissionStatus.setBackgroundColor(0xFF0F2A0F.toInt())
            binding.tvPermissionStatus.setTextColor(0xFF4ADE80.toInt())
        } else {
            val missing = mutableListOf<String>()
            if (!phoneGranted) missing.add("전화 권한")
            if (!batteryOk) missing.add("배터리 최적화 해제")
            if (!overlayOk) missing.add("다른 앱 위에 표시")
            binding.tvPermissionStatus.text = "⚠️ 미완료: ${missing.joinToString(", ")}"
            binding.tvPermissionStatus.setBackgroundColor(0xFF2A1F00.toInt())
            binding.tvPermissionStatus.setTextColor(0xFFFBBF24.toInt())
        }

        addLog("상태 — 전화권한:$phoneGranted / 배터리:$batteryOk / 오버레이:$overlayOk")
    }

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<out String>, grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 100) {
            val allGranted = grantResults.isNotEmpty() &&
                    grantResults.all { it == PackageManager.PERMISSION_GRANTED }
            if (allGranted) startMonitorService()
            updateStatus()
        }
    }

    override fun onResume() {
        super.onResume()
        updateStatus()
    }

    fun addLog(message: String) {
        val time = SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault()).format(Date())
        logBuilder.append("[$time] $message\n")
        runOnUiThread {
            binding.tvLog.text = logBuilder.toString()
            binding.scrollLog.post { binding.scrollLog.fullScroll(android.view.View.FOCUS_DOWN) }
        }
    }
}
