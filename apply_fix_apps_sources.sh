#!/data/data/com.termux/files/usr/bin/bash
# JarvisApp: (1) galat app (PhonePe) na khule, (2) lambe URL wala Sources dher chhota.
# Repo root (~/JarvisApp) mein chalao.
set -e
D=app/src/main/java/com/jarvis/app
CH=$D/CommandHandler.kt; SC=$D/SelfCheck.kt
[ -f "$CH" ] && [ -f "$SC" ] || { echo "Repo root (~/JarvisApp) mein chalao"; exit 1; }
grep -q "fun wordMatch" "$CH" && { echo "Pehle se laga hua hai."; exit 0; }
one() { [ "$(grep -cF "$2" "$1" || true)" = 1 ] || { echo "Anchor nahi mila ($2), kuch nahi badla."; exit 1; }; }
one "$CH" '    private fun findByLabel('
one "$CH" 'fun openByLabel(context: Context, wanted: String): String {'
one "$CH" '} else if (l.contains(w) || (l.length >= 3 && w.contains(l))) {'
one "$CH" 'return if (bestScore >= minScore) best else null'
one "$SC" '    fun sourcesBlock(sources: List<Source>): String {'
one "$SC" '.append(title.take(80)).append(" - ").append(s.url)'
W="${TMPDIR:-$HOME}"
cp "$CH" "$W/CommandHandler.kt.bak"; cp "$SC" "$W/SelfCheck.kt.bak"

cat > "$W/fa_helpers.txt" <<'BLOCK'
    // Galat app na khule: poore shabd par milaan, paise wale apps sirf pakke naam par, dialer seedha
    private val DIALER_WORDS = setOf(
        "dialer", "dailer", "dialar", "dayalar", "dial", "phone", "call", "calls",
        "फोन", "फ़ोन", "कॉल", "डायलर", "डायलर"
    )
    private val DIALER_FILLER = setOf(
        "mera", "mere", "meri", "my", "the", "app", "ka", "ki", "ko", "apna", "apni", "default",
        "open", "kholo", "khol", "karo", "मेरा", "मेरे", "मेरी", "ओपन", "खोलो", "करो"
    )

    private fun isDialerWanted(wanted: String): Boolean {
        val toks = wanted.lowercase().split(Regex("\\s+")).filter { it.isNotBlank() && it !in DIALER_FILLER }
        return toks.isNotEmpty() && toks.all { it in DIALER_WORDS }
    }

    /** "phone" ab "PhonePe" se nahi milta, par "Phone by Google" se milta hai */
    private fun wordMatch(label: String, wanted: String): Boolean {
        val a = " " + label.lowercase().replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim() + " "
        val b = " " + wanted.lowercase().replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim() + " "
        if (b.trim().length < 3) return false
        return a.contains(b) || (a.trim().length >= 3 && b.contains(a))
    }

    /** Paise/bank wale apps andaaze se kabhi nahi khulte: pakka (poora) naam chahiye */
    private fun moneyGuard(pick: Pair<String, String>?, score: Int): Pair<String, String>? {
        if (pick == null || score >= 4) return pick
        val l = pick.first.lowercase()
        val money = listOf("phonepe", "paytm", "gpay", "google pay", "bhim", "upi", "bank", "wallet", "cred", "payment")
        return if (money.any { l.contains(it) }) null else pick
    }

BLOCK
cat > "$W/fa_dialer.txt" <<'BLOCK'
        if (isDialerWanted(wanted)) return launchIntent(context, Intent(Intent.ACTION_DIAL), "Dialer khol diya! 📞")
BLOCK
cat > "$W/fa_short.txt" <<'BLOCK'
    /** Bahut lamba (jaise %E0%A4... wala) link poora na dikhao, sirf site ka naam */
    private fun shortUrl(u: String): String {
        val host = try { java.net.URI(u).host ?: "" } catch (e: Exception) { "" }
        val h = host.removePrefix("www.")
        return if (u.length <= 70 || h.isBlank()) u else h
    }

BLOCK

sed -i 's#} else if (l.contains(w) || (l.length >= 3 && w.contains(l))) {#} else if (wordMatch(app.first, wanted)) {#' "$CH"
sed -i 's#return if (bestScore >= minScore) best else null#return moneyGuard(if (bestScore >= minScore) best else null, bestScore)#' "$CH"
sed -i '/    private fun findByLabel(/{
e cat "'"$W"'/fa_helpers.txt"
}' "$CH"
sed -i '/fun openByLabel(context: Context, wanted: String): String {/r '"$W"'/fa_dialer.txt' "$CH"

sed -i 's#\.append(title\.take(80))\.append(" - ")\.append(s\.url)#.append(title.take(80)).append(" - ").append(shortUrl(s.url))#' "$SC"
sed -i '/    fun sourcesBlock(sources: List<Source>): String {/{
e cat "'"$W"'/fa_short.txt"
}' "$SC"

OK1=$(grep -c 'wordMatch(app.first, wanted)\|moneyGuard(if\|isDialerWanted(wanted)) return' "$CH")
OK2=$(grep -c 'shortUrl(s.url)' "$SC")
echo "CommandHandler: $OK1 badlaav (3 hone chahiye), SelfCheck: $OK2 (1 hona chahiye)"
[ "$OK1" = 3 ] && [ "$OK2" = 1 ] && echo "OK: app-fix aur sources-fix lag gaye (backups: $W)"
echo "Ab: git add -A && git commit -m 'Fix wrong app open, shorten sources' && git push"
