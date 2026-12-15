package com.jarvis.app

import java.util.concurrent.CopyOnWriteArrayList

/**
 * Jarvi bol raha hai ya nahi, iski ek hi jagah ki khabar. Chat aur floating Jarvi bolna shuru/band karte waqt yahan bataate hain,
 * aur 3D character ki screen sunti hai (munh hilane ke liye). Koi sunne wala na ho to kuch nahi hota.
 */
object AvatarSpeech {
    interface Listener { fun onSpeaking(on: Boolean, text: String) }

    @Volatile var speaking = false
        private set
    private val listeners = CopyOnWriteArrayList<Listener>()

    fun add(l: Listener) { if (!listeners.contains(l)) listeners.add(l) }
    fun remove(l: Listener) { listeners.remove(l) }

    fun start(text: String) {
        speaking = true
        for (l in listeners) try { l.onSpeaking(true, text) } catch (_: Exception) {}
    }

    fun stop() {
        speaking = false
        for (l in listeners) try { l.onSpeaking(false, "") } catch (_: Exception) {}
    }
}
