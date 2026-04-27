package com.phishingguard

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.telephony.TelephonyManager
import android.util.Log

class PhoneStateReceiver : BroadcastReceiver() {

    companion object {
        private var lastState = TelephonyManager.EXTRA_STATE_IDLE
        private var lastNumber = ""
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return

        val state = intent.getStringExtra(TelephonyManager.EXTRA_STATE) ?: return
        val number = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER) ?: lastNumber

        Log.d("PhishingGuard", "전화 상태: $state / 번호: $number")

        // 번호가 들어오면 저장
        if (number.isNotEmpty()) lastNumber = number

        when (state) {
            TelephonyManager.EXTRA_STATE_RINGING -> {
                if (lastState == TelephonyManager.EXTRA_STATE_IDLE) {
                    Log.d("PhishingGuard", "수신 전화 감지! 번호: $lastNumber")

                    // 서비스 먼저 시작
                    val svcIntent = Intent(context, CallMonitorService::class.java).apply {
                        putExtra("caller_number", lastNumber)
                        putExtra("state", "ringing")
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        context.startForegroundService(svcIntent)
                    } else {
                        context.startService(svcIntent)
                    }

                    // 수신 화면 실행
                    val activityIntent = Intent(context, IncomingCallActivity::class.java).apply {
                        putExtra("caller_number", lastNumber)
                        putExtra("trigger_time", System.currentTimeMillis())
                        putExtra("is_test", false)
                        addFlags(
                            Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP
                        )
                    }
                    context.startActivity(activityIntent)
                }
            }
            TelephonyManager.EXTRA_STATE_IDLE -> {
                // 통화 종료
                context.stopService(Intent(context, CallMonitorService::class.java))
                lastNumber = ""
            }
        }
        lastState = state
    }
}
