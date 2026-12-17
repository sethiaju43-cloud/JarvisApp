#!/data/data/com.termux/files/usr/bin/bash
# JarvisApp: 3 naye tools: get_weather, read_clipboard, read_url.
# Repo root (~/JarvisApp) mein chalao.
set -e
D=app/src/main/java/com/jarvis/app
R=$D/ToolRegistry.kt; B=$D/ToolBrain.kt; T=$D/TaskLogic.kt
[ -f "$R" ] && [ -f "$B" ] || { echo "Repo root (~/JarvisApp) mein chalao"; exit 1; }
grep -q '"get_weather"' "$R" && { echo "Pehle se laga hua hai."; exit 0; }
grep -qF 'tool("now_playing"' "$R" || { echo "Registry anchor nahi mila, kuch nahi badla."; exit 1; }
grep -qF '"find_tool" -> findTool(call.args.optString("query", ""))' "$B" || { echo "ToolBrain when-anchor nahi mila, kuch nahi badla."; exit 1; }
grep -qF 'private fun searchWeb(q: String): ToolOutput {' "$B" || { echo "ToolBrain helper-anchor nahi mila, kuch nahi badla."; exit 1; }
W="${TMPDIR:-$HOME}"
cp "$R" "$W/ToolRegistry.kt.bak"; cp "$B" "$W/ToolBrain.kt.bak"; [ -f "$T" ] && cp "$T" "$W/TaskLogic.kt.bak"

cat > "$W/nt_registry.txt" <<'BLOCK'
        tool(
            "get_weather", "Get the current weather and today's forecast for a city.",
            listOf(strP("city", "City name, e.g. Bhubaneswar", maxLen = 60)),
            group = "extra", kw = listOf("weather", "mausam", "temperature", "rain", "barish", "baarish", "garmi", "thand")
        ),
        tool("read_clipboard", "Read out the text the user copied to the clipboard.", group = "extra", kw = listOf("clipboard", "copied", "paste", "copy")),
        tool(
            "read_url", "Open a web page link and return its main text so it can be summarised.",
            listOf(strP("url", "Full link starting with http or https", maxLen = 300, pattern = URL_PATTERN)),
            group = "extra", kw = listOf("link", "url", "page", "website", "article", "padho")
        ),
BLOCK

cat > "$W/nt_when.txt" <<'BLOCK'
                "get_weather" -> weather(call.args.optString("city", ""))
                "read_clipboard" -> readClipboard()
                "read_url" -> readUrl(call.args.optString("url", ""))
BLOCK

cat > "$W/nt_helpers.txt" <<'BLOCK'
    // ---- naye tools: mausam, clipboard padhna, link padhna ----

    private fun httpText(url: String, max: Int = 200_000): String {
        val req = okhttp3.Request.Builder().url(url).header("User-Agent", "Mozilla/5.0 (Android) Jarvi").build()
        return Net.api.newCall(req).execute().use { r ->
            if (!r.isSuccessful) throw java.io.IOException("HTTP " + r.code)
            r.peekBody(max.toLong()).string()
        }
    }

    private fun weatherWord(code: Int): String = when (code) {
        0 -> "aasmaan saaf"
        1, 2, 3 -> "halke baadal"
        45, 48 -> "kohra"
        in 51..57 -> "halki phuhaar"
        in 61..67 -> "baarish"
        in 71..77 -> "baraf"
        in 80..82 -> "baarish ki bauchhar"
        in 95..99 -> "aandhi-toofan"
        else -> "mausam badalta hua"
    }

    private fun weather(cityIn: String): ToolOutput {
        val city = cityIn.trim()
        if (city.isBlank()) return ToolOutput("Kaun se sheher ka mausam? Sheher ka naam poochho.", silent = true)
        return try {
            val g = httpText("https://geocoding-api.open-meteo.com/v1/search?count=1&language=en&name=" + java.net.URLEncoder.encode(city, "UTF-8"))
            val hit = org.json.JSONObject(g).optJSONArray("results")?.optJSONObject(0)
                ?: return ToolOutput("'" + city + "' naam ka sheher nahi mila. Naam dobara bolo.", silent = true)
            val lat = hit.optDouble("latitude")
            val lon = hit.optDouble("longitude")
            val name = hit.optString("name", city)
            val w = httpText(
                "https://api.open-meteo.com/v1/forecast?latitude=" + lat + "&longitude=" + lon +
                    "&current=temperature_2m,apparent_temperature,relative_humidity_2m,weather_code,wind_speed_10m" +
                    "&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max&timezone=auto&forecast_days=1"
            )
            val j = org.json.JSONObject(w)
            val c = j.getJSONObject("current")
            val d = j.getJSONObject("daily")
            val line = name + ": abhi " + Math.round(c.getDouble("temperature_2m")) + " degree (mehsoos " +
                Math.round(c.getDouble("apparent_temperature")) + "), " + weatherWord(c.optInt("weather_code", 0)) +
                ", nami " + c.optInt("relative_humidity_2m") + " percent, hawa " + Math.round(c.getDouble("wind_speed_10m")) + " km/h. " +
                "Aaj kam se kam " + Math.round(d.getJSONArray("temperature_2m_min").getDouble(0)) +
                ", zyada se zyada " + Math.round(d.getJSONArray("temperature_2m_max").getDouble(0)) +
                " degree, baarish ki sambhavna " + d.getJSONArray("precipitation_probability_max").optInt(0) + " percent."
            ToolOutput(ToolPrompt.untrusted("WEATHER open-meteo.com", line), silent = true)
        } catch (e: Exception) {
            ToolOutput("Mausam abhi nahi mil paya (internet ya server ki dikkat): " + (e.message ?: "").take(80), silent = true)
        }
    }

    private fun readClipboard(): ToolOutput {
        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        val t = try { cm.primaryClip?.getItemAt(0)?.coerceToText(ctx)?.toString() } catch (e: Exception) { null }
        if (t.isNullOrBlank()) {
            return ToolOutput("Clipboard khali hai (ya Android ne abhi padhne nahi diya, app khula rakhke dobara bolo).", silent = true)
        }
        if (Regex("^\\s*[0-9]{4,8}\\s*$").matches(t)) {
            return ToolOutput("Clipboard mein ek code (OTP jaisa) hai. Privacy ke liye main use nahi padhungi.", silent = true)
        }
        return ToolOutput(ToolPrompt.untrusted("CLIPBOARD", t.take(1500)), silent = true)
    }

    private fun htmlToText(h: String): String {
        var s = h.replace(Regex("(?is)<(script|style|noscript|svg|head)\\b.*?</\\1>"), " ")
        s = s.replace(Regex("(?is)<br\\s*/?>|</p>|</div>|</li>|</h[1-6]>"), "\n")
        s = s.replace(Regex("(?s)<[^>]*>"), " ")
        s = s.replace("&nbsp;", " ").replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&#39;", "'")
        s = s.replace(Regex("[ \\t\\u00A0]+"), " ").replace(Regex("\\s*\\n\\s*"), "\n").trim()
        return s
    }

    private fun readUrl(urlIn: String): ToolOutput {
        val url = urlIn.trim()
        val u = try { java.net.URI(url) } catch (e: Exception) { null }
        val host = u?.host?.lowercase() ?: ""
        val scheme = u?.scheme?.lowercase() ?: ""
        if ((scheme != "http" && scheme != "https") || host.isBlank()) {
            return ToolOutput("Ye link sahi nahi lag raha.", silent = true)
        }
        val privateHost = host == "localhost" || host.endsWith(".local") || host.endsWith(".internal") || host.contains(":") ||
            Regex("^(10\\.|127\\.|192\\.168\\.|169\\.254\\.|172\\.(1[6-9]|2[0-9]|3[01])\\.|0\\.)").containsMatchIn(host)
        if (privateHost) return ToolOutput("Ye ghar ya private network ka link hai, ise nahi kholungi.", silent = true)
        return try {
            val text = htmlToText(httpText(url, 300_000))
            if (text.isBlank()) ToolOutput("Page se text nahi mila (shayad JavaScript wala page hai).", silent = true)
            else ToolOutput(ToolPrompt.untrusted("WEB PAGE " + host, text.take(3500)), silent = true)
        } catch (e: Exception) {
            ToolOutput("Link nahi khul paya: " + (e.message ?: "").take(80), silent = true)
        }
    }

BLOCK

sed -i '/tool("now_playing"/r '"$W"'/nt_registry.txt' "$R"
sed -i '/"find_tool" -> findTool(call.args.optString("query", ""))/r '"$W"'/nt_when.txt' "$B"
sed -i '/private fun searchWeb(q: String): ToolOutput {/{
e cat "'"$W"'/nt_helpers.txt"
}' "$B"
if [ -f "$T" ] && grep -qF '"get_battery_status", "find_tool")' "$T"; then
  sed -i 's/"get_battery_status", "find_tool")/"get_battery_status", "find_tool", "get_weather", "read_clipboard", "read_url")/' "$T"
fi

N1=$(grep -c '"get_weather"\|"read_clipboard"\|"read_url"' "$R"); N2=$(grep -c '"get_weather" ->\|"read_clipboard" ->\|"read_url" ->' "$B")
echo "Registry mein $N1 tool, ToolBrain mein $N2 case (dono 3 hone chahiye)"
[ "$N1" = 3 ] && [ "$N2" = 3 ] && echo "OK: 3 naye tools lag gaye (backups: $W)"
echo "Ab: git add -A && git commit -m 'New tools: weather, clipboard, url' && git push"
