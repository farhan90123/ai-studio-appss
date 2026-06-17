package com.example.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.service.voice.VoiceInteractionSession
import android.util.Log

class JarvisInteractionSession(context: Context) : VoiceInteractionSession(context) {
    override fun onCreate() {
        super.onCreate()
    }

    override fun onShow(args: Bundle?, showFlags: Int) {
        super.onShow(args, showFlags)
        Log.d("JarvisAssistSession", "onShow triggered via gesture. Launching AssistantOverlayActivity...")
        try {
            val intent = Intent(context, com.example.ui.AssistantOverlayActivity::class.java).apply {
                action = Intent.ACTION_ASSIST
                putExtra("assistant_launch", true)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            startAssistantActivity(intent)
        } catch (e: Exception) {
            Log.e("JarvisAssistSession", "Error starting assistant activity: ${e.message}", e)
        }
        finish()
    }
}
