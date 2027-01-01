package com.jarvis.app

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Bitmap
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.core.content.ContextCompat
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class JarvisAccessibilityService : AccessibilityService() {

    companion object {
        var instance: JarvisAccessibilityService? = null

        // In apps ki screen Jarvi padhegi nahi aur uski photo bhi nahi legi
        private val PRIVATE_PREFIXES = listOf(
            "com.phonepe", "com.google.android.apps.nbu.paisa", "net.one97.paytm",
            "in.org.npci", "com.dreamplug", "com.mobikwik", "com.freecharge", "com.bharatpe",
            "com.google.android.apps.walletnfcrel",
            "com.google.android.apps.messaging", "com.android.mms",
            "com.samsung.android.messaging", "com.miui.mms",
            "com.google.android.apps.authenticator2", "com.authy",
            "com.bitwarden", "com.x8bit.bitwarden", "com.lastpass", "com.onepassword",
            "com.agilebits", "com.dashlane", "org.keepassdroid", "keepass2android"
        )
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}

    override fun onInterrupt() {}

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        instance = null
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        instance = null
        super.onDestroy()
    }

    private fun nap(ms: Long) {
        try {
            Thread.sleep(ms)
        } catch (e: Exception) {
        }
    }

    fun goBack() = performGlobalAction(GLOBAL_ACTION_BACK)

    fun goHome() = performGlobalAction(GLOBAL_ACTION_HOME)

    fun openRecents() = performGlobalAction(GLOBAL_ACTION_RECENTS)

    // Neeche scroll = ungli neeche se upar swipe
    fun scrollDown() = swipe(0.7f, 0.3f)

    // Upar scroll = ungli upar se neeche swipe
    fun scrollUp() = swipe(0.3f, 0.7f)

    private fun swipe(fromY: Float, toY: Float) {
        val dm = resources.displayMetrics
        val w = dm.widthPixels
        val h = dm.heightPixels
        val path = Path().apply {
            moveTo(w / 2f, h * fromY)
            lineTo(w / 2f, h * toY)
        }
        val g = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 400))
            .build()
        dispatchGesture(g, null, null)
    }

    fun tapAt(x: Float, y: Float) {
        val path = Path()
        path.moveTo(x, y)
        val g = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 80))
            .build()
        dispatchGesture(g, null, null)
    }

    fun doubleTapAt(x: Float, y: Float) {
        val p1 = Path()
        p1.moveTo(x, y)
        val p2 = Path()
        p2.moveTo(x, y)
        val g = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(p1, 0, 60))
            .addStroke(GestureDescription.StrokeDescription(p2, 160, 60))
            .build()
        dispatchGesture(g, null, null)
    }

    fun tapCenter() {
        val dm = resources.displayMetrics
        tapAt(dm.widthPixels / 2f, dm.heightPixels / 2f)
    }

    private fun activeRoot(): AccessibilityNodeInfo? {
        try {
            val r = rootInActiveWindow
            if (r != null) return r
            for (w in windows) {
                if (w.isActive) {
                    val x = w.root
                    if (x != null) return x
                }
            }
        } catch (e: Exception) {
        }
        return null
    }

    /** Abhi jo app screen par hai uska package naam */
    fun currentPackage(): String {
        return try {
            activeRoot()?.packageName?.toString() ?: ""
        } catch (e: Exception) {
            ""
        }
    }

    /** Bank, UPI, message aur password apps private hain: unki screen nahi padhni */
    fun isPrivateApp(): Boolean {
        val pkg = currentPackage().lowercase()
        if (pkg.isEmpty()) return false
        if (pkg.contains("bank") || pkg.contains("upi") || pkg.contains("wallet")) return true
        return PRIVATE_PREFIXES.any { pkg.startsWith(it) }
    }

    /** Abhi jo app screen par hai uska naam (jaise WhatsApp) */
    fun currentAppLabel(): String {
        val pkg = currentPackage()
        if (pkg.isEmpty()) return ""
        if (pkg == packageName) return "Jarvis"
        return try {
            val pm = packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
        } catch (e: Exception) {
            pkg
        }
    }

    private fun labelOf(n: AccessibilityNodeInfo): String {
        val t = n.text
        if (t != null && t.toString().isNotBlank()) return t.toString().trim()
        val d = n.contentDescription
        if (d != null && d.toString().isNotBlank()) return d.toString().trim()
        return ""
    }

    private fun isMenuLike(s: String): Boolean {
        val l = s.lowercase()
        return l.contains("more options") || l.contains("action menu") || l.contains("menu") ||
            l.contains("overflow") || l.contains("three dot") || l.contains("3 dot") ||
            l.contains("dismiss") || l.contains("share")
    }

    private fun collectNodes(
        n: AccessibilityNodeInfo?,
        out: ArrayList<AccessibilityNodeInfo>,
        depth: Int
    ) {
        if (n == null || depth > 40 || out.size > 1500) return
        out.add(n)
        for (i in 0 until n.childCount) {
            collectNodes(n.getChild(i), out, depth + 1)
        }
    }

    private fun hasClickableParent(n: AccessibilityNodeInfo): Boolean {
        var cur: AccessibilityNodeInfo? = n.parent
        var d = 0
        while (cur != null && d < 6) {
            if (cur.isClickable) return true
            cur = cur.parent
            d++
        }
        return false
    }

    /** WhatsApp ka Send button dhundho: pehle resource-id, phir label (English/Hindi). Sirf WhatsApp screen par. */
    private fun findWhatsAppSend(): List<AccessibilityNodeInfo> {
        val found = ArrayList<AccessibilityNodeInfo>()
        try {
            val root = activeRoot() ?: return found
            if (!WhatsAppLogic.isWhatsAppPackage(root.packageName?.toString())) return found
            val all = ArrayList<AccessibilityNodeInfo>()
            collectNodes(root, all, 0)
            for (n in all) {
                if (!n.isVisibleToUser) continue
                val id = n.viewIdResourceName ?: ""
                val label = labelOf(n)
                // Mic button ki id bhi "send" ho sakti hai: label "Voice message" ho to use Send na maano
                val byId = id.endsWith(":id/send") && !WhatsAppLogic.isVoiceLabel(label)
                if (byId || WhatsAppLogic.isSendLabel(label)) found.add(n)
            }
        } catch (e: Exception) {
            ErrorLog.record(this, "whatsapp-send-dhundna", e)
        }
        return found
    }

    /** WhatsApp mein Send button abhi screen par dikh raha hai? (message box mein likha ho tabhi dikhta hai) */
    fun whatsAppSendVisible(): Boolean {
        return findWhatsAppSend().isNotEmpty()
    }

    /** WhatsApp ka Send button dabao. true = click ho gaya */
    fun clickWhatsAppSend(): Boolean {
        try {
            for (n in findWhatsAppSend()) {
                var cur: AccessibilityNodeInfo? = n
                var depth = 0
                while (cur != null && depth < 4) {
                    if (cur.isClickable && cur.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true
                    cur = cur.parent
                    depth++
                }
            }
        } catch (e: Exception) {
            ErrorLog.record(this, "whatsapp-send", e)
        }
        return false
    }

    /** WhatsApp search ke natije: naam wali rows (typing box aur lambe message-snippet chhodke) */
    private fun findWhatsAppRows(words: List<String>, maxLen: Int): List<AccessibilityNodeInfo> {
        val out = ArrayList<AccessibilityNodeInfo>()
        try {
            val root = activeRoot() ?: return out
            if (!WhatsAppLogic.isWhatsAppPackage(root.packageName?.toString())) return out
            val all = ArrayList<AccessibilityNodeInfo>()
            collectNodes(root, all, 0)
            val seen = HashSet<String>()
            for (n in all) {
                if (!n.isVisibleToUser || n.isEditable) continue
                val label = labelOf(n)
                if (label.isEmpty() || label.length > maxLen) continue
                if (WhatsAppLogic.isStatusRow(label) || WhatsAppLogic.isAvatarRow(label) || WhatsAppLogic.isNoticeRow(label)) continue
                if (!WhatsAppLogic.matchesAllWords(label, words)) continue
                if (seen.add(label.lowercase())) out.add(n)
            }
        } catch (e: Exception) {
            ErrorLog.record(this, "whatsapp-search", e)
        }
        return out
    }

    /**
     * Screen ki pehchaan (hash): dikhne wale text/naam + checked/selected/focused ki haalat. Tap se pehle aur baad milane ke liye.
     * 0 = pata nahi (accessibility ya private app). Text sirf phone par hash hota hai, kahin bheja nahi jata.
     */
    fun screenFingerprint(): Int {
        try {
            if (isPrivateApp()) return 0
            val root = activeRoot() ?: return 0
            val all = ArrayList<AccessibilityNodeInfo>()
            collectNodes(root, all, 0)
            var h = (root.packageName?.toString() ?: "").hashCode()
            for (n in all) {
                if (!n.isVisibleToUser) continue
                val label = labelOf(n)
                val state = (if (n.isChecked) 1 else 0) + (if (n.isSelected) 2 else 0) + (if (n.isFocused) 4 else 0)
                if (label.isEmpty() && state == 0) continue
                h = 31 * h + label.hashCode()
                h = 31 * h + state
            }
            return if (h == 0) 1 else h
        } catch (e: Exception) {
            return 0
        }
    }

    /** WhatsApp mein ab kisi chat ka message box dikh raha hai? (search screen ka box "Search" hota hai, chat ka "Message") */
    fun whatsAppChatOpen(): Boolean {
        try {
            val root = activeRoot() ?: return false
            if (!WhatsAppLogic.isWhatsAppPackage(root.packageName?.toString())) return false
            val all = ArrayList<AccessibilityNodeInfo>()
            collectNodes(root, all, 0)
            for (n in all) {
                if (!n.isVisibleToUser || !n.isEditable) continue
                val hint = n.hintText?.toString() ?: ""
                if (WhatsAppLogic.isMessageBoxHint(hint + " " + labelOf(n))) return true
            }
        } catch (e: Exception) {
        }
        return false
    }

    /** WhatsApp search ke natije ke naam */
    fun whatsAppResultNames(words: List<String>, maxLen: Int): List<String> {
        return findWhatsAppRows(words, maxLen).map { labelOf(it) }
    }

    /** Search ke natije mein is naam wali row dabao (chat khul jati hai). true = click ho gaya */
    fun clickWhatsAppResult(name: String): Boolean {
        try {
            val words = name.lowercase().split(' ').filter { it.isNotBlank() }
            for (n in findWhatsAppRows(words, 80)) {
                if (!labelOf(n).equals(name, ignoreCase = true)) continue
                var cur: AccessibilityNodeInfo? = n
                var depth = 0
                while (cur != null && depth < 6) {
                    if (cur.isClickable && cur.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true
                    cur = cur.parent
                    depth++
                }
            }
        } catch (e: Exception) {
            ErrorLog.record(this, "whatsapp-chat", e)
        }
        return false
    }

    /** Screen par sabse sahi match wali cheez dabao (menu/3-dot ko kam number milta hai) */
    fun clickBest(text: String): Boolean {
        try {
            val root = activeRoot() ?: return false
            val want = text.trim().lowercase()
            if (want.isEmpty()) return false
            val all = ArrayList<AccessibilityNodeInfo>()
            collectNodes(root, all, 0)
            var best: AccessibilityNodeInfo? = null
            var bestScore = 0
            for (n in all) {
                if (!n.isVisibleToUser) continue
                val label = labelOf(n).lowercase()
                if (label.isEmpty()) continue
                if (label.contains("exit") && !want.contains("exit")) continue
                var score = 0
                if (label == want) {
                    score = 100
                } else if (label.startsWith(want)) {
                    score = 80
                } else if (label.contains(want)) {
                    score = 50
                } else if (label.length >= 3 && want.contains(label)) {
                    score = 30
                }
                if (score == 0) continue
                if (isMenuLike(label) && !isMenuLike(want)) score -= 60
                val r = Rect()
                n.getBoundsInScreen(r)
                val area = r.width().toLong() * r.height().toLong()
                score += Math.min(20L, area / 20000L).toInt()
                if (n.isClickable || hasClickableParent(n)) score += 10
                if (score > bestScore) {
                    best = n
                    bestScore = score
                }
            }
            val b = best ?: return false
            if (bestScore < 30) return false
            var cur: AccessibilityNodeInfo? = b
            var depth = 0
            while (cur != null && depth < 8) {
                if (cur.isClickable) {
                    if (cur.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true
                    break
                }
                cur = cur.parent
                depth++
            }
            val rr = Rect()
            b.getBoundsInScreen(rr)
            tapAt(rr.centerX().toFloat(), rr.centerY().toFloat())
            return true
        } catch (e: Exception) {
            return false
        }
    }

    fun clickByText(text: String): Boolean {
        return clickBest(text)
    }

    // ---------- Video: bada karna aur aage-peeche karna ----------
    /** Video wali jagah ka beech ka y (portrait mein upar, landscape mein beech) */
    private fun playerCenterY(): Float {
        val dm = resources.displayMetrics
        if (dm.widthPixels > dm.heightPixels) return dm.heightPixels / 2f
        try {
            val root = activeRoot()
            if (root != null) {
                val all = ArrayList<AccessibilityNodeInfo>()
                collectNodes(root, all, 0)
                for (n in all) {
                    val id = n.viewIdResourceName ?: continue
                    if (id.contains("player", true) && n.isVisibleToUser) {
                        val r = Rect()
                        n.getBoundsInScreen(r)
                        if (r.width() > dm.widthPixels * 0.8 &&
                            r.height() > dm.heightPixels * 0.12 &&
                            r.top < dm.heightPixels * 0.4
                        ) {
                            return r.centerY().toFloat()
                        }
                    }
                }
            }
        } catch (e: Exception) {
        }
        return dm.heightPixels * 0.17f
    }

    private fun clickFullscreenButton(): Boolean {
        return clickBest("enter fullscreen") || clickBest("enter full screen") ||
            clickBest("fullscreen") || clickBest("full screen")
    }

    /** Video ko full screen karo (background thread se bulao) */
    fun enterFullscreen(): Boolean {
        if (clickFullscreenButton()) return true
        // Button chhupa hai: video par tap karke dikhao, phir dabao
        val dm = resources.displayMetrics
        tapAt(dm.widthPixels / 2f, playerCenterY())
        nap(400)
        return ScreenWait.until(3000L, 300L) { clickFullscreenButton() }
    }

    /** Video aage ya peeche karo: YouTube ke double-tap se (ek baar = 10 second) */
    fun seekVideo(forward: Boolean, times: Int) {
        val dm = resources.displayMetrics
        val x = if (forward) dm.widthPixels * 0.82f else dm.widthPixels * 0.18f
        val y = playerCenterY()
        for (i in 0 until times) {
            doubleTapAt(x, y)
            nap(550)
        }
    }

    /** Jahan cursor hai (ya pehla likhne wala dabba) wahan text likho */
    /** Hindi bola ho to bhi box mein English akshar (Hinglish) likho. Settings key "type_latin", default ON */
    private fun latinTyping(): Boolean {
        return try {
            getSharedPreferences("jarvis", MODE_PRIVATE).getBoolean("type_latin", true)
        } catch (e: Exception) {
            true
        }
    }

    fun typeText(text: String): Boolean {
        val typed = if (latinTyping()) ContactSearch.english(text) else text
        try {
            val root = activeRoot() ?: return false
            var target: AccessibilityNodeInfo? = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
            if (target == null || !target.isEditable) {
                target = findEditable(root)
            }
            if (target == null) return false
            val args = Bundle()
            args.putCharSequence(
                AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, typed
            )
            return target.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        } catch (e: Exception) {
            return false
        }
    }

    private fun findEditable(n: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        if (n == null) return null
        if (n.isEditable) return n
        for (i in 0 until n.childCount) {
            val r = findEditable(n.getChild(i))
            if (r != null) return r
        }
        return null
    }

    /** Screen par jo kuch dikh raha hai wo sab text lautao (sabse upar app ka naam) */
    fun readScreenText(): String {
        try {
            if (isPrivateApp()) return ""
            val root = activeRoot() ?: return ""
            val sb = StringBuilder()
            sb.append("APP: ").append(currentAppLabel()).append("\n")
            collectText(root, sb, 0)
            return sb.toString().trim()
        } catch (e: Exception) {
            return ""
        }
    }

    private fun collectText(n: AccessibilityNodeInfo?, sb: StringBuilder, depth: Int) {
        if (n == null || depth > 40 || sb.length > 5000) return
        if (!n.isVisibleToUser) return
        // Password wale dabbe ko mat padho
        if (n.isPassword) return
        val line = labelOf(n)
        if (line.isNotEmpty() && !sb.endsWith(line + "\n")) {
            sb.append(line).append("\n")
        }
        for (i in 0 until n.childCount) {
            collectText(n.getChild(i), sb, depth + 1)
        }
    }

    /** Screen ka ek hissa, apni jagah (upar/neeche pixel) ke saath */
    class ScreenRow(val top: Int, val bottom: Int, val text: String)

    /** Screen ke hisse jagah ke saath, upar se neeche. Private app ya kuch na mile to khaali list. */
    fun screenRows(): List<ScreenRow> {
        try {
            if (isPrivateApp()) return emptyList()
            val root = activeRoot() ?: return emptyList()
            val list = findMainList(root)
            val out = ArrayList<ScreenRow>()
            if (list != null) {
                for (i in 0 until list.childCount) {
                    val c = list.getChild(i) ?: continue
                    if (!c.isVisibleToUser) continue
                    val sb = StringBuilder()
                    collectText(c, sb, 0)
                    val txt = blockText(sb.toString())
                    if (txt.length >= 2) {
                        val r = Rect()
                        c.getBoundsInScreen(r)
                        out.add(ScreenRow(r.top, r.bottom, txt))
                    }
                }
            }
            if (out.size < 2) {
                out.clear()
                gapRows(root, out)
            }
            out.sortBy { it.top }
            return out
        } catch (e: Exception) {
            return emptyList()
        }
    }

    private fun gapRows(root: AccessibilityNodeInfo, out: MutableList<ScreenRow>) {
        val lines = ArrayList<TextLine>()
        fun walk(n: AccessibilityNodeInfo?, depth: Int) {
            if (n == null || depth > 40 || lines.size > 400) return
            if (!n.isVisibleToUser || n.isPassword) return
            val t = n.text?.toString()?.trim() ?: ""
            if (t.isNotEmpty()) {
                val r = Rect()
                n.getBoundsInScreen(r)
                if (r.height() > 0) lines.add(TextLine(r.top, r.bottom, t))
            }
            for (i in 0 until n.childCount) walk(n.getChild(i), depth + 1)
        }
        walk(root, 0)
        if (lines.isEmpty()) return
        lines.sortBy { it.top }
        val avg = lines.map { it.bottom - it.top }.average().toInt().coerceAtLeast(20)
        var curTop = lines[0].top
        var curBottom = lines[0].bottom
        val sb = StringBuilder(lines[0].text)
        for (i in 1 until lines.size) {
            val l = lines[i]
            if (l.top - curBottom > avg) {
                out.add(ScreenRow(curTop, curBottom, sb.toString()))
                sb.setLength(0)
                sb.append(l.text)
                curTop = l.top
                curBottom = l.bottom
            } else {
                sb.append(". ").append(l.text)
                if (l.bottom > curBottom) curBottom = l.bottom
            }
        }
        out.add(ScreenRow(curTop, curBottom, sb.toString()))
    }

    /** Screen ke hisse (chat/row/card), upar se neeche. Private app ya kuch na mile to khaali list. */
    fun screenBlocks(): List<String> {
        try {
            if (isPrivateApp()) return emptyList()
            val root = activeRoot() ?: return emptyList()
            val list = findMainList(root)
            val out = ArrayList<Pair<Int, String>>()
            if (list != null) {
                for (i in 0 until list.childCount) {
                    val c = list.getChild(i) ?: continue
                    if (!c.isVisibleToUser) continue
                    val sb = StringBuilder()
                    collectText(c, sb, 0)
                    val txt = blockText(sb.toString())
                    if (txt.length >= 2) {
                        val r = Rect()
                        c.getBoundsInScreen(r)
                        out.add(Pair(r.top, txt))
                    }
                }
            }
            if (out.size < 2) {
                out.clear()
                gapBlocks(root, out)
            }
            out.sortBy { it.first }
            return out.map { it.second }
        } catch (e: Exception) {
            return emptyList()
        }
    }

    private fun blockText(raw: String): String =
        raw.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.joinToString(". ")

    /** Sabse bada scroll hone wala dabba (jisme kam se kam 2 rows hon) */
    private fun findMainList(root: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        var best: AccessibilityNodeInfo? = null
        var bestArea = 0L
        fun walk(n: AccessibilityNodeInfo?, depth: Int) {
            if (n == null || depth > 30) return
            if (n.isScrollable && n.childCount >= 2 && n.isVisibleToUser) {
                val r = Rect()
                n.getBoundsInScreen(r)
                val area = r.width().toLong() * r.height().toLong()
                if (area > bestArea) {
                    best = n
                    bestArea = area
                }
            }
            for (i in 0 until n.childCount) walk(n.getChild(i), depth + 1)
        }
        walk(root, 0)
        return best
    }

    private class TextLine(val top: Int, val bottom: Int, val text: String)

    /** Scroll wala dabba na mile to: text ki lines ko khali jagah (gap) se hisson mein todo */
    private fun gapBlocks(root: AccessibilityNodeInfo, out: MutableList<Pair<Int, String>>) {
        val lines = ArrayList<TextLine>()
        fun walk(n: AccessibilityNodeInfo?, depth: Int) {
            if (n == null || depth > 40 || lines.size > 400) return
            if (!n.isVisibleToUser || n.isPassword) return
            val t = n.text?.toString()?.trim() ?: ""
            if (t.isNotEmpty()) {
                val r = Rect()
                n.getBoundsInScreen(r)
                if (r.height() > 0) lines.add(TextLine(r.top, r.bottom, t))
            }
            for (i in 0 until n.childCount) walk(n.getChild(i), depth + 1)
        }
        walk(root, 0)
        if (lines.isEmpty()) return
        lines.sortBy { it.top }
        val avg = lines.map { it.bottom - it.top }.average().toInt().coerceAtLeast(20)
        var curTop = lines[0].top
        var curBottom = lines[0].bottom
        val sb = StringBuilder(lines[0].text)
        for (i in 1 until lines.size) {
            val l = lines[i]
            if (l.top - curBottom > avg) {
                out.add(Pair(curTop, sb.toString()))
                sb.setLength(0)
                sb.append(l.text)
                curTop = l.top
                curBottom = l.bottom
            } else {
                sb.append(". ").append(l.text)
                if (l.bottom > curBottom) curBottom = l.bottom
            }
        }
        out.add(Pair(curTop, sb.toString()))
    }

    /** Quick Settings ka tile aur uski halat: on = true/false, pata nahi = null */
    class TileHit(val label: String, val on: Boolean?)

    private fun tileLabels(n: AccessibilityNodeInfo): List<String> {
        val out = ArrayList<String>()
        val t = n.text?.toString()?.trim()
        if (!t.isNullOrEmpty()) out.add(normLabel(t))
        val d = n.contentDescription?.toString()?.trim()
        if (!d.isNullOrEmpty()) out.add(normLabel(d))
        return out
    }

    // Android ke naam mein "Wi‑Fi" ka hyphen alag type ka hota hai; sab ko seedha "-" bana do
    private fun normLabel(s: String): String =
        s.lowercase().replace('\u2011', '-').replace('\u2010', '-').replace('\u2013', '-')

    private fun scoreNode(n: AccessibilityNodeInfo, names: List<String>): Int {
        var score = 0
        for (label in tileLabels(n)) {
            if (label.isEmpty() || label.length > 80) continue
            for (w in names) {
                if (label == w) score = maxOf(score, 100)
                else if (label.startsWith(w)) score = maxOf(score, 80)
                else if (label.contains(w)) score = maxOf(score, 50)
            }
        }
        return score
    }

    /** Settings page par ek row ka switch: checked = on/off, hasSwitch = row mein switch mila ya nahi */
    class SwitchHit(val label: String, val checked: Boolean?, val hasSwitch: Boolean)

    private fun collectCheckables(n: AccessibilityNodeInfo, out: MutableList<AccessibilityNodeInfo>, depth: Int) {
        if (depth > 6) return
        if (n.isCheckable) out.add(n)
        for (i in 0 until n.childCount) {
            val c = n.getChild(i) ?: continue
            collectCheckables(c, out, depth + 1)
        }
    }

    /** Is label wali row ka switch (usi row ka, doosri row ka nahi). Na mile to null */
    private fun switchNear(n: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        if (n.isCheckable) return n
        val nr = Rect()
        n.getBoundsInScreen(nr)
        var cur: AccessibilityNodeInfo? = n.parent
        var up = 0
        while (cur != null && up < 4) {
            val found = ArrayList<AccessibilityNodeInfo>()
            collectCheckables(cur, found, 0)
            if (found.isNotEmpty()) {
                var best: AccessibilityNodeInfo? = null
                var bd = Int.MAX_VALUE
                for (c in found) {
                    val r = Rect()
                    c.getBoundsInScreen(r)
                    val d = Math.abs(r.centerY() - nr.centerY())
                    if (d < bd) {
                        bd = d
                        best = c
                    }
                }
                return if (best != null && bd <= 110) best else null
            }
            cur = cur.parent
            up++
        }
        return null
    }

    private fun labelCandidates(names: List<String>): List<AccessibilityNodeInfo> {
        val root = activeRoot() ?: return emptyList()
        val all = ArrayList<AccessibilityNodeInfo>()
        collectNodes(root, all, 0)
        val scored = ArrayList<Pair<Int, AccessibilityNodeInfo>>()
        for (n in all) {
            if (!n.isVisibleToUser) continue
            val s = scoreNode(n, names)
            if (s > 0) scored.add(Pair(s, n))
        }
        scored.sortByDescending { it.first }
        return scored.map { it.second }
    }

    private fun switchFor(names: List<String>): AccessibilityNodeInfo? {
        for (n in labelCandidates(names)) {
            val sw = switchNear(n)
            if (sw != null) return sw
        }
        return null
    }

    fun findSwitch(names: List<String>): SwitchHit? {
        try {
            val cands = labelCandidates(names)
            if (cands.isEmpty()) return null
            for (n in cands) {
                val sw = switchNear(n)
                if (sw != null) return SwitchHit(tileLabels(n).firstOrNull() ?: "", sw.isChecked, true)
            }
            return SwitchHit(tileLabels(cands[0]).firstOrNull() ?: "", null, false)
        } catch (e: Exception) {
            return null
        }
    }

    private fun clickNodeOrParent(start: AccessibilityNodeInfo): Boolean {
        var cur: AccessibilityNodeInfo? = start
        var d = 0
        while (cur != null && d < 4) {
            if (cur.isClickable) return cur.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            cur = cur.parent
            d++
        }
        val r = Rect()
        start.getBoundsInScreen(r)
        if (r.width() <= 0 || r.height() <= 0) return false
        tapAt(r.exactCenterX(), r.exactCenterY())
        return true
    }

    /** Click na chale to usi jagah par seedha ungli se tap */
    private fun tapNodeCenter(n: AccessibilityNodeInfo): Boolean {
        val r = Rect()
        n.getBoundsInScreen(r)
        if (r.width() <= 0 || r.height() <= 0) return false
        tapAt(r.exactCenterX(), r.exactCenterY())
        return true
    }

    /** Label wali row ka switch dabao. true = dab gaya */
    fun clickSwitch(names: List<String>): Boolean {
        try {
            val sw = switchFor(names) ?: return false
            return clickNodeOrParent(sw) || tapNodeCenter(sw)
        } catch (e: Exception) {
            return false
        }
    }

    /** Switch wali nahi, aage ke page ki row ho to use kholo */
    fun clickRow(names: List<String>): Boolean {
        try {
            val n = labelCandidates(names).firstOrNull() ?: return false
            return clickNodeOrParent(n)
        } catch (e: Exception) {
            return false
        }
    }

    private fun bestTileNode(names: List<String>): AccessibilityNodeInfo? {
        val root = activeRoot() ?: return null
        val all = ArrayList<AccessibilityNodeInfo>()
        collectNodes(root, all, 0)
        var best: AccessibilityNodeInfo? = null
        var bestScore = 0
        for (n in all) {
            if (!n.isVisibleToUser) continue
            val labels = ArrayList<String>(tileLabels(n))
            val p = n.parent
            if (p != null && p.isClickable) {
                for (x in tileLabels(p)) if (x !in labels) labels.add(x)
            }
            var score = 0
            for (label in labels) {
                if (label.isEmpty() || label.length > 80) continue
                for (w in names) {
                    if (label == w) score = maxOf(score, 100)
                    else if (label.startsWith(w)) score = maxOf(score, 80)
                    else if (label.contains(w)) score = maxOf(score, 50)
                }
            }
            if (score == 0) continue
            if (n.isClickable || hasClickableParent(n)) score += 10
            if (score > bestScore) {
                best = n
                bestScore = score
            }
        }
        return best
    }

    private fun stateFrom(s: String): Boolean? {
        val t = " " + s.replace(Regex("[^\\p{L}\\p{N}]+"), " ") + " "
        val off = t.contains(" off ") || t.contains(" disabled ") || t.contains(" बंद ")
        val on = t.contains(" on ") || t.contains(" enabled ") || t.contains(" चालू ")
        return if (on && !off) true else if (off && !on) false else null
    }

    private fun tileOn(n: AccessibilityNodeInfo): Boolean? {
        var cur: AccessibilityNodeInfo? = n
        var d = 0
        while (cur != null && d < 6) {
            if (cur.isCheckable) return cur.isChecked
            if (Build.VERSION.SDK_INT >= 30) {
                val sd = cur.stateDescription?.toString()
                if (sd != null) {
                    val r = stateFrom(sd.lowercase())
                    if (r != null) return r
                }
            }
            val cd = cur.contentDescription?.toString()
            if (cd != null) {
                val r = stateFrom(cd.lowercase())
                if (r != null) return r
            }
            cur = cur.parent
            d++
        }
        return null
    }

    /** Naam ki list se tile dhundo (Quick Settings khula ho tab). Na mile to null */
    fun findTile(names: List<String>): TileHit? {
        try {
            val b = bestTileNode(names) ?: return null
            val label = tileLabels(b).firstOrNull() ?: ""
            return TileHit(label, tileOn(b))
        } catch (e: Exception) {
            return null
        }
    }

    /** Naam ki list wala tile dabao (ACTION_CLICK). true = dab gaya */
    fun clickTile(names: List<String>): Boolean {
        try {
            val b = bestTileNode(names) ?: return false
            var cur: AccessibilityNodeInfo? = b
            var d = 0
            while (cur != null && d < 8) {
                if (cur.isClickable) return cur.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                cur = cur.parent
                d++
            }
            return b.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        } catch (e: Exception) {
            return false
        }
    }

    /** Tile ka beech ka point (ungli se tap karne ke liye). Na mile to null */
    fun tileCenter(names: List<String>): Pair<Float, Float>? {
        try {
            val b = bestTileNode(names) ?: return null
            var cur: AccessibilityNodeInfo? = b
            var d = 0
            while (cur != null && d < 8) {
                if (cur.isClickable) break
                cur = cur.parent
                d++
            }
            val node = cur ?: b
            val r = Rect()
            node.getBoundsInScreen(r)
            if (r.width() <= 0 || r.height() <= 0) return null
            return Pair(r.exactCenterX(), r.exactCenterY())
        } catch (e: Exception) {
            return null
        }
    }

    /** Quick Settings ka page badlo: next = true to agla page (ungli dayen se bayen) */
    fun swipeTilesPage(next: Boolean) {
        val dm = resources.displayMetrics
        val w = dm.widthPixels
        val h = dm.heightPixels
        val y = h * 0.27f
        val from = if (next) w * 0.85f else w * 0.15f
        val to = if (next) w * 0.15f else w * 0.85f
        val path = Path().apply {
            moveTo(from, y)
            lineTo(to, y)
        }
        val g = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 250))
            .build()
        dispatchGesture(g, null, null)
    }

    // ---------- YouTube / Enter ----------

    /** Search results mein "... play video" wale items (upar se neeche), ads aur Shorts chhodkar */
    private fun videoResultNodes(): List<AccessibilityNodeInfo> {
        val root = activeRoot() ?: return emptyList()
        val all = ArrayList<AccessibilityNodeInfo>()
        collectNodes(root, all, 0)
        val out = ArrayList<Pair<Int, AccessibilityNodeInfo>>()
        for (n in all) {
            if (!n.isVisibleToUser) continue
            val cd = n.contentDescription?.toString() ?: continue
            val l = cd.lowercase()
            if (!l.contains("play video")) continue
            if (l.contains("sponsored") || l.contains("shorts")) continue
            val r = Rect()
            n.getBoundsInScreen(r)
            if (r.height() <= 0) continue
            out.add(Pair(r.top, n))
        }
        out.sortBy { it.first }
        return out.map { it.second }
    }

    fun firstVideoResultTitle(): String? {
        try {
            val n = videoResultNodes().firstOrNull() ?: return null
            return VideoTitle.clean(n.contentDescription?.toString() ?: "")
        } catch (e: Exception) {
            return null
        }
    }

    /** Pehla video dabao. Click mana ho to ungli se tap; list abhi badal rahi ho to 4 baar koshish */
    fun clickFirstVideoResult(): Boolean {
        for (i in 0 until 4) {
            try {
                val n = videoResultNodes().firstOrNull()
                if (n != null && (clickNodeOrParent(n) || tapNodeCenter(n))) return true
            } catch (e: Exception) {
                ErrorLog.record(this, "video-click", e)
            }
            Thread.sleep(400)
        }
        return false
    }

    /** Pehle video ke beech mein seedha ungli se tap (jab click "ho gaya" bole par video na khule) */
    fun tapFirstVideoResult(): Boolean {
        try {
            val n = videoResultNodes().firstOrNull() ?: return false
            return tapNodeCenter(n)
        } catch (e: Exception) {
            return false
        }
    }

    /** Screen ki unchai y par jo video hai use ungli se tap karo. Naam lautata hai, wahan video na ho to null */
    fun tapVideoAt(y: Int): String? {
        try {
            val nodes = videoResultNodes()
            val boxes = nodes.map { n -> Rect().also { n.getBoundsInScreen(it) } }
            val i = ScreenPartCommand.indexAt(boxes.map { it.top }, boxes.map { it.bottom }, y)
            if (i < 0 || !tapNodeCenter(nodes[i])) return null
            return VideoTitle.clean(nodes[i].contentDescription?.toString() ?: "")
        } catch (e: Exception) {
            return null
        }
    }

    /** YouTube ka video player (watch_player) screen par kahan hai. Na dikhe to null */
    fun ytPlayerBounds(): Rect? {
        try {
            val root = activeRoot() ?: return null
            val all = ArrayList<AccessibilityNodeInfo>()
            collectNodes(root, all, 0)
            for (n in all) {
                val id = n.viewIdResourceName ?: continue
                if (id.endsWith("watch_player") && n.isVisibleToUser) {
                    val r = Rect()
                    n.getBoundsInScreen(r)
                    if (r.width() > 0 && r.height() > 0) return r
                }
            }
        } catch (e: Exception) {
        }
        return null
    }

    /** Player ke daaye (aage) ya baaye (peeche) hisse par double-tap, times baar */
    fun doubleTapInPlayer(forward: Boolean, times: Int): Boolean {
        val r = ytPlayerBounds() ?: return false
        val x = if (forward) r.left + r.width() * 0.82f else r.left + r.width() * 0.18f
        val y = r.centerY().toFloat()
        for (i in 0 until times) {
            doubleTapAt(x, y)
            Thread.sleep(550)
        }
        return true
    }

    /** Jahan cursor hai wahan Enter / Search dabao (Android 11+) */
    fun pressEnter(): Boolean {
        try {
            val root = activeRoot() ?: return false
            val f = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: return false
            if (Build.VERSION.SDK_INT >= 30) {
                return f.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id)
            }
            return false
        } catch (e: Exception) {
            return false
        }
    }

    /** Screenshot lo (sirf background thread se bulao). Na mile to null */
    fun screenshotBlocking(): Bitmap? {
        if (Build.VERSION.SDK_INT < 30) return null
        val latch = CountDownLatch(1)
        val holder = arrayOfNulls<Bitmap>(1)
        try {
            takeScreenshot(
                Display.DEFAULT_DISPLAY,
                ContextCompat.getMainExecutor(this),
                object : AccessibilityService.TakeScreenshotCallback {
                    override fun onSuccess(result: AccessibilityService.ScreenshotResult) {
                        try {
                            val hw = Bitmap.wrapHardwareBuffer(
                                result.hardwareBuffer, result.colorSpace
                            )
                            if (hw != null) {
                                holder[0] = hw.copy(Bitmap.Config.ARGB_8888, false)
                            }
                            result.hardwareBuffer.close()
                        } catch (e: Exception) {
                        }
                        latch.countDown()
                    }

                    override fun onFailure(errorCode: Int) {
                        ErrorLog.recordText(this@JarvisAccessibilityService, "screenshot", "code " + errorCode)
                        latch.countDown()
                    }
                }
            )
        } catch (e: Exception) {
            return null
        }
        try {
            latch.await(5, TimeUnit.SECONDS)
        } catch (e: Exception) {
        }
        return holder[0]
    }
}
