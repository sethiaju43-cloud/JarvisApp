package com.jarvis.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import java.io.File

/** Phone aur SD card mein file ka naam dhoondho. Kuch nahi badalta, naam phone se bahar nahi jata */
object FileFind {
    fun find(ctx: Context, text: String): String {
        val app = ctx.applicationContext
        val words = FileFindLogic.query(text) ?: return "Samajh nahi aaya kaunsi file 🙂"
        if (words.isEmpty()) return "Kaunsi file? Naam ke saath bolo, jaise \"meri resume file kahan hai\" 🙂"
        val allowed = if (Build.VERSION.SDK_INT >= 30) Environment.isExternalStorageManager()
        else app.checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
        if (!allowed) return askAccess(app)

        val roots = mutableListOf(Environment.getExternalStorageDirectory())
        // SD card: ".../XXXX/Android/data/..." se card ka asli folder
        for (d in app.getExternalFilesDirs(null).filterNotNull()) {
            val root = File(d.path.substringBefore("/Android/"))
            if (roots.none { it.path == root.path }) roots.add(root)
        }
        val found = mutableListOf<File>()
        val end = System.currentTimeMillis() + 8000L
        var adhoora = false
        val queue = ArrayDeque<File>(roots)
        while (queue.isNotEmpty() && found.size < 200) {
            if (System.currentTimeMillis() > end) {
                adhoora = true
                break
            }
            val list = queue.removeFirst().listFiles() ?: continue
            for (f in list) {
                if (f.isDirectory) {
                    if (f.name != "Android" && !f.name.startsWith(".")) queue.add(f)
                } else if (FileFindLogic.matches(f.name, words)) {
                    found.add(f)
                }
            }
        }
        val note = if (adhoora) "\n(Time khatam hua, poora phone nahi dekh paayi.)" else ""
        if (found.isEmpty()) {
            return "\"" + words.joinToString(" ") + "\" naam ki file nahi mili 🙂 File ka naam angrezi mein likhkar dekho." + note
        }
        val top = found.sortedByDescending { it.lastModified() }.take(5)
        val main = Environment.getExternalStorageDirectory().path
        val lines = top.mapIndexed { i, f ->
            val folder = (f.parent ?: "").replace(main, "Phone")
            (i + 1).toString() + ". " + f.name + "\n   📁 " + folder + " (" + size(f.length()) + ")"
        }
        return found.size.toString() + " file mili 📄\n" + lines.joinToString("\n") + note
    }

    private fun size(b: Long): String = if (b >= 1048576) (b / 1048576).toString() + " MB" else (b / 1024 + 1).toString() + " KB"

    private fun askAccess(app: Context): String {
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                app.startActivity(
                    Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:" + app.packageName))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            } catch (e: Exception) {
                ErrorLog.record(app, "file-access", e)
            }
            return "Files dekhne ki ijazat chahiye 🔒 Jo screen khuli hai usme \"Allow access to manage all files\" ON karo, phir dobara bolo."
        }
        return "Files dekhne ki ijazat chahiye 🔒 Settings → Apps → Jarvi → Permissions → Files ON karo, phir dobara bolo."
    }
}
