package com.jarvis.app

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.net.Uri
import android.os.SystemClock
import android.view.KeyEvent
import java.util.Locale

/*
 * YouTube ka seedha controller (Maya jaisa): search + pehla video play, aage/peeche, like, subscribe,
 * skip ad, pause, resume, next, previous. Har kaam ke baad jahan ho sake wahan check karta hai,
 * aur jahan check nahi ho sakta wahan saaf bolta hai ki pakka nahi pata.
 */
object YouTubeControl {

    private const val YT = "com.google.android.youtube"

    fun run(ctx: Context, cmd: YtCmd): String {
        val t0 = System.currentTimeMillis()
        return try {
            val msg = exec(ctx, cmd)
            msg + " (" + String.format(Locale.ENGLISH, "%.1f", (System.currentTimeMillis() - t0) / 1000.0) + " sec)"
        } catch (e: Exception) {
            ErrorLog.record(ctx, "yt-" + cmd.kind.name, e)
            "YouTube ka kaam karte waqt dikkat aayi 😕 'error batao' bolo."
        }
    }

    /** Jarvi jahan khadi hai wahan wala video dabao (naam se search nahi) */
    fun playHere(ctx: Context): String {
        val svc = JarvisAccessibilityService.instance
            ?: return "Accessibility band hai. Settings → Accessibility → Jarvis ON karo."
        val feet = FloatingService.feetPoint()
            ?: return "Jarvi screen par nahi dikh rahi. Use chalu karo aur gaane par khada karo 🙂"
        FloatingService.freezeWalk()
        CommandHandler.petHidden(true)
        try {
            Thread.sleep(400) // Jarvi hat jaye taaki tap video par lage
            val title = svc.tapVideoAt(feet.second)
                ?: return "Jahan main khadi hun wahan YouTube ka video nahi mila 😕 YouTube ki list kholo aur mujhe gaane par rakho."
            val end = System.currentTimeMillis() + 5000L
            while (System.currentTimeMillis() < end) {
                if (svc.ytPlayerBounds() != null) return "▶️ Chal raha hai: $title"
                Thread.sleep(300)
            }
            return "⚠️ '$title' par tap kiya, par pakka nahi ki chala"
        } catch (e: Exception) {
            ErrorLog.record(ctx, "yt-here", e)
            return "Gaana dabate waqt dikkat aayi 😕"
        } finally {
            CommandHandler.petHidden(false)
        }
    }

    private fun mediaKey(ctx: Context, code: Int, okText: String): String {
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
        return okText
    }

    private fun exec(ctx: Context, cmd: YtCmd): String {
        when (cmd.kind) {
            YtKind.PAUSE -> return mediaKey(ctx, KeyEvent.KEYCODE_MEDIA_PAUSE, "⏸️ Pause ka signal bheja (player ne mana kiya ho to pata nahi)")
            YtKind.RESUME -> return mediaKey(ctx, KeyEvent.KEYCODE_MEDIA_PLAY, "▶️ Play ka signal bheja (player ne mana kiya ho to pata nahi)")
            YtKind.NEXT -> return mediaKey(ctx, KeyEvent.KEYCODE_MEDIA_NEXT, "⏭️ Agle video ka signal bheja")
            YtKind.PREV -> return mediaKey(ctx, KeyEvent.KEYCODE_MEDIA_PREVIOUS, "⏮️ Pichle video ka signal bheja")
            else -> {
            }
        }
        val svc = JarvisAccessibilityService.instance
            ?: return "Accessibility band hai, isliye YouTube par kaam nahi kar sakti. Settings → Accessibility → Jarvis ON karo."
        return when (cmd.kind) {
            YtKind.SEARCH -> searchPlay(ctx, svc, cmd.query, false)
            YtKind.SEARCH_PLAY -> searchPlay(ctx, svc, cmd.query, true)
            YtKind.SEEK -> seek(ctx, svc, cmd.secs)
            YtKind.LIKE -> {
                if (svc.clickTile(listOf("like this video", "like"))) "👍 Like button dabaya (YouTube ne liya ya nahi, pakka nahi)"
                else "Like button nahi dikha 😕 (YouTube mein video khula hona chahiye)"
            }
            YtKind.SUBSCRIBE -> {
                if (svc.findTile(listOf("subscribed")) != null) "Pehle se subscribed hai 👍"
                else if (svc.clickTile(listOf("subscribe to", "subscribe"))) "🔔 Subscribe button dabaya (pakka nahi ki ho gaya)"
                else "Subscribe button nahi dikha 😕"
            }
            YtKind.SKIP_AD -> {
                if (svc.clickTile(listOf("skip ads", "skip ad", "skip"))) "⏭️ Skip ad dabaya"
                else "Skip button nahi dikha (ad nahi hai ya abhi skip nahi ho sakta)"
            }
            else -> "Ye YouTube kaam mujhe samajh nahi aaya"
        }
    }

    private fun searchPlay(ctx: Context, svc: JarvisAccessibilityService, q0: String, play: Boolean): String {
        // Search English akshar (Hinglish) mein, Hindi bola ho tab bhi
        val q = ContactSearch.english(q0)
        CommandHandler.petHidden(true)
        try {
            val i = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=" + Uri.encode(q)))
            if (ctx.packageManager.getLaunchIntentForPackage(YT) != null) i.setPackage(YT)
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            svc.startActivity(i)
            if (!play) return "🔎 YouTube par '$q' ke results khol diye"
            var title: String? = null
            val end = System.currentTimeMillis() + 9000L
            while (System.currentTimeMillis() < end) {
                title = svc.firstVideoResultTitle()
                if (title != null) break
                Thread.sleep(300)
            }
            if (title == null) {
                ErrorLog.recordText(ctx, "yt-noresult", "'" + q + "' ke results nahi dikhe. screen: " + svc.readScreenText().replace("\n", " | ").take(160))
                return "YouTube khula par '$q' ka koi video nahi dikha 😕"
            }
            if (!svc.clickFirstVideoResult()) {
                ErrorLog.recordText(ctx, "yt-noclick", "'" + title + "' mila par click aur tap dono nahi hue")
                return "Pehla video ('$title') mila par dab nahi paaya 😕"
            }
            AdSkipper.start()
            val end2 = System.currentTimeMillis() + 6000L
            val tapAfter = System.currentTimeMillis() + 2500L
            var tapped = false
            while (System.currentTimeMillis() < end2) {
                if (svc.ytPlayerBounds() != null) return "▶️ Chal raha hai: $title"
                // Click ke baad bhi player nahi khula: ek baar ungli se tap (results na dikhen to kuch nahi hota)
                if (!tapped && System.currentTimeMillis() > tapAfter) {
                    tapped = true
                    svc.tapFirstVideoResult()
                }
                Thread.sleep(300)
            }
            return "⚠️ '$title' par tap kiya par player nahi dikha, pakka nahi ki play hua"
        } finally {
            CommandHandler.petHidden(false)
        }
    }

    private fun currentPos(st: PlaybackState): Long {
        var p = st.position
        if (st.state == PlaybackState.STATE_PLAYING) {
            val dt = SystemClock.elapsedRealtime() - st.lastPositionUpdateTime
            p += (dt * st.playbackSpeed).toLong()
        }
        return p
    }

    /** true = seek hua (position se check kiya), false = bheja par nahi hua, null = ye raasta nahi chala */
    private fun seekViaSession(ctx: Context, deltaMs: Long): Boolean? {
        return try {
            val msm = ctx.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
            val list = msm.getActiveSessions(ComponentName(ctx, JarviNotificationListener::class.java))
            val c = list.firstOrNull { it.packageName == YT } ?: return null
            val st = c.playbackState ?: return null
            if ((st.actions and PlaybackState.ACTION_SEEK_TO) == 0L) return null
            var target = currentPos(st) + deltaMs
            val dur = c.metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
            if (dur > 0L && target > dur - 1000L) target = dur - 1000L
            if (target < 0L) target = 0L
            c.transportControls.seekTo(target)
            Thread.sleep(900)
            val st2 = c.playbackState ?: return null
            val after = currentPos(st2)
            after >= target - 2500L && after <= target + 6000L
        } catch (e: Throwable) {
            null
        }
    }

    private fun seek(ctx: Context, svc: JarvisAccessibilityService, secs: Int): String {
        val dir = if (secs >= 0) "aage" else "peeche"
        val n = Math.abs(secs)
        val via = seekViaSession(ctx, secs * 1000L)
        if (via == true) return "✅ Video $n sec $dir ho gaya (position se check kiya)"
        if (via == false) {
            ErrorLog.recordText(ctx, "yt-seek", "session seek bheja par position nahi badli")
            return "⚠️ Seek bheja par position badli nahi dikhi. Pakka nahi ki video $dir hua."
        }
        val times = ((n + 9) / 10).coerceIn(1, 12)
        CommandHandler.petHidden(true)
        try {
            if (!svc.doubleTapInPlayer(secs >= 0, times)) return "Video player screen par nahi dikha 😕 (YouTube mein video kholo)"
            return "⏩ Player par $times baar double-tap kiya. Pakka nahi ki video $dir hua (check nahi ho sakta); YouTube ek baar mein 10 sec badhata hai."
        } finally {
            CommandHandler.petHidden(false)
        }
    }
}
