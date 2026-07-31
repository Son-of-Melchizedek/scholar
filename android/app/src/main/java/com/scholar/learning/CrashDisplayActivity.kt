package com.scholar.learning

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.ScrollView
import android.widget.TextView

/**
 * Debug-only crash display: shows the last uncaught exception's stack trace
 * on screen so a crash can be diagnosed without adb. Launched by the uncaught
 * exception handler installed in MainActivity (debug builds only).
 * Deliberately plain Android views + system theme — must work even if
 * Compose or the app theme is the crash.
 */
class CrashDisplayActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val trace = try {
            openFileInput("crash.txt").bufferedReader().use { it.readText() }
        } catch (e: Exception) {
            "No crash.txt found. (Crash may be native — not caught by the Java handler.)"
        }
        val text = TextView(this).apply {
            text = "SCHOLAR DEBUG CRASH REPORT\n\n$trace"
            textSize = 11f
            setPadding(24, 24, 24, 24)
        }
        val scroll = ScrollView(this).apply { addView(text) }
        setContentView(scroll)
        title = "Crash report — screenshot this"
    }

    companion object {
        fun show(context: android.content.Context) {
            val intent = Intent(context, CrashDisplayActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            context.startActivity(intent)
        }
    }
}
