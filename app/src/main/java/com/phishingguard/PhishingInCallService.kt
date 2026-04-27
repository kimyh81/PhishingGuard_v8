package com.phishingguard

import android.content.Intent
import android.telecom.Call
import android.telecom.InCallService
import android.util.Log

class PhishingInCallService : InCallService() {

    override fun onCallAdded(call: Call) {
        super.onCallAdded(call)
        Log.d("PhishingGuard", "InCallService: 전화 감지됨!")

        val state = call.state
        // 수신 전화(RINGING) 또는 걸려오는 전화만 처리
        if (state == Call.STATE_RINGING) {
            val details = call.details
            val number = details?.handle?.schemeSpecificPart ?: "번호 없음"
            Log.d("PhishingGuard", "수신 번호: $number")
            launchIncomingScreen(number)
        }

        // 상태 변화 콜백 등록
        call.registerCallback(object : Call.Callback() {
            override fun onStateChanged(call: Call, state: Int) {
                if (state == Call.STATE_RINGING) {
                    val number = call.details?.handle?.schemeSpecificPart ?: "번호 없음"
                    launchIncomingScreen(number)
                }
            }
        })
    }

    private fun launchIncomingScreen(number: String) {
        val intent = Intent(this, IncomingCallActivity::class.java).apply {
            putExtra("caller_number", number)
            putExtra("trigger_time", System.currentTimeMillis())
            putExtra("is_test", false)
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            )
        }
        startActivity(intent)
    }

    override fun onCallRemoved(call: Call) {
        super.onCallRemoved(call)
        Log.d("PhishingGuard", "InCallService: 통화 종료")
    }
}
