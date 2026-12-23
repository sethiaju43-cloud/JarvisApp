package com.jarvis.app

import android.content.BroadcastReceiver
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener

/**
 * Reminder ka samay aane par notification ke saath bolkar bhi yaad dilana (2 baar).
 * Phone silent ya vibrate par ho to chup rehti hai, sirf notification aata hai.
 */
object ReminderSpeaker {

    fun fireAndSpeak(app: Context, id: Long, pending: BroadcastReceiver.PendingResult?) {
        // fire() ek-baar wale reminder ko list se hata deta hai, isliye message pehle le lo
        val message = try {
            Reminders.list(app).firstOrNull { it.id == id }?.message
        } catch (e: Exception) {
            null
        }
        Reminders.fire(app, id)
        if (message == null) {
            done(pending)
            return
        }
        try {
            speak(app, message, pending)
        } catch (e: Exception) {
            done(pending)
        }
    }

    private fun done(pending: BroadcastReceiver.PendingResult?) {
        try {
            pending?.finish()
        } catch (e: Exception) {
        }
    }

    private fun speak(app: Context, message: String, pending: BroadcastReceiver.PendingResult?) {
        val audio = app.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        if (audio.ringerMode != AudioManager.RINGER_MODE_NORMAL) {
            done(pending)
            return
        }
        val main = Handler(Looper.getMainLooper())
        var tts: TextToSpeech? = null
        var finished = false
        val end = Runnable {
            if (!finished) {
                finished = true
                try {
                    tts?.shutdown()
                } catch (e: Exception) {
                }
                done(pending)
            }
        }
        // Android receiver ko zyada der nahi deta: 9 second par har haal mein band
        main.postDelayed(end, 9000L)
        val text = "Yaad dilaa rahi hoon: $message"
        tts = TextToSpeech(app) { status ->
            main.post {
                val t = tts
                if (finished || t == null || status != TextToSpeech.SUCCESS) {
                    end.run()
                } else {
                    try {
                        VoiceHelper.apply(app, t, text)
                        t.setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_ALARM)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                                .build()
                        )
                        t.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                            override fun onStart(utteranceId: String?) {}

                            override fun onDone(utteranceId: String?) {
                                if (utteranceId == "rem2") main.post(end)
                            }

                            @Deprecated("Deprecated in Java")
                            override fun onError(utteranceId: String?) {
                                main.post(end)
                            }
                        })
                        t.speak(text, TextToSpeech.QUEUE_FLUSH, null, "rem1")
                        t.speak(text, TextToSpeech.QUEUE_ADD, null, "rem2")
                    } catch (e: Exception) {
                        end.run()
                    }
                }
            }
        }
    }
}
