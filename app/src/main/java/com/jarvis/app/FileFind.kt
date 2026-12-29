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
    // aakhri list: "pehla wala" / "haan" isi par chalta hai (2 minute tak)
    private var pending: List<File> = emptyList()
    private var pendingAct = FileCmdLogic.Act.OPEN
    private var pendingAt = 0L

    private fun remember(act: FileCmdLogic.Act, files: List<File>) {
        pending = files
        pendingAct = act
        pendingAt = System.currentTimeMillis()
    }

    private fun allowed(app: Context): Boolean =
        if (Build.VERSION.SDK_INT >= 30) Environment.isExternalStorageManager()
        else app.checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED

    /** Pichhli list ka jawab. Baat kisi aur cheez ki ho to list bhool jao (purana "haan" delete na kare) */
    @Synchronized
    fun answer(ctx: Context, said: String): String? {
        val list = pending
        if (list.isEmpty()) return null
        val act = pendingAct
        val fresh = System.currentTimeMillis() - pendingAt < 120000L
        pending = emptyList()
        if (!fresh) return null
        val app = ctx.applicationContext
        if (FileCmdLogic.no(said)) return "Theek hai, kuch nahi kiya 👍"
        if (list.size == 1 && FileCmdLogic.yes(said)) {
            return when (act) {
                FileCmdLogic.Act.DELETE -> trash(app, list[0])
                FileCmdLogic.Act.SEND -> send(app, list[0])
                else -> open(app, list[0])
            }
        }
        val i = FileCmdLogic.pick(said, list.size) ?: return null
        if (act == FileCmdLogic.Act.DELETE) return confirmDelete(list[i])
        remember(act, list)
        return if (act == FileCmdLogic.Act.SEND) send(app, list[i]) else open(app, list[i])
    }

    /** kholo / delete / folder */
    @Synchronized
    fun run(ctx: Context, cmd: FileCmdLogic.Cmd): String {
        val app = ctx.applicationContext
        if (!allowed(app)) return askAccess(app)
        if (cmd.act == FileCmdLogic.Act.FOLDER) return folder(app, cmd.words[0])
        if (cmd.words.isEmpty()) return "Kaunsi file? Naam ke saath bolo 🙂"
        val (found, _) = search(app, cmd.words)
        if (found.isEmpty()) return "\"" + cmd.words.joinToString(" ") + "\" naam ki file nahi mili 🙂"
        val top = found.sortedByDescending { it.lastModified() }.take(4)
        if (found.size == 1) {
            if (cmd.act == FileCmdLogic.Act.DELETE) return confirmDelete(top[0])
            remember(cmd.act, top)
            return if (cmd.act == FileCmdLogic.Act.SEND) send(app, top[0]) else open(app, top[0])
        }
        remember(cmd.act, top)
        val lines = top.mapIndexed { i, f -> (i + 1).toString() + ". " + f.name + " (" + size(f.length()) + ")" }
        val ask = when (cmd.act) {
            FileCmdLogic.Act.DELETE -> "Kaunsi delete karun?"
            FileCmdLogic.Act.SEND -> "Kaunsi bhejun?"
            else -> "Kaunsi kholun?"
        }
        val more = if (found.size > 4) "\n(" + found.size + " mili, nayi 4 dikhayi. Poora naam bolo to aur saaf hoga.)" else ""
        return lines.joinToString("\n") + more + "\n" + ask + " \"pehla wala\" ya \"2\" bolo."
    }

    private fun confirmDelete(f: File): String {
        remember(FileCmdLogic.Act.DELETE, listOf(f))
        return "Ye file hata dun?\n📄 " + f.name + "\n📁 " + (f.parent ?: "") + "\n(haan / nahi)"
    }

    /** Mitata nahi: JarviTrash folder mein rakhta hai, taaki wapas mil sake */
    private fun trash(app: Context, f: File): String {
        return try {
            val main = Environment.getExternalStorageDirectory().path
            val root = if (f.path.startsWith(main)) main else f.path.split("/").take(3).joinToString("/")
            val bin = File(root, "JarviTrash")
            bin.mkdirs()
            var to = File(bin, f.name)
            if (to.exists()) to = File(bin, System.currentTimeMillis().toString() + "_" + f.name)
            if (f.renameTo(to)) "Hata di ✅ " + f.name + " ab JarviTrash folder mein hai. Wapas chahiye to wahan se le sakte ho."
            else "File hat nahi payi 😕"
        } catch (e: Exception) {
            ErrorLog.record(app, "file-trash", e)
            "File hat nahi payi 😕"
        }
    }

    private fun open(app: Context, f: File): String {
        return try {
            val uri = androidx.core.content.FileProvider.getUriForFile(app, app.packageName + ".eye", f)
            val mime = android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(f.extension.lowercase()) ?: "*/*"
            app.startActivity(
                Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            )
            "Khol rahi hun 📂 " + f.name
        } catch (e: Exception) {
            ErrorLog.record(app, "file-open", e)
            "Ye file kholne wali app nahi mili 😕 " + f.name
        }
    }

    /** WhatsApp kholta hai; chat aur bhejne ka button user khud dabata hai */
    private fun send(app: Context, f: File): String {
        val mime = android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(f.extension.lowercase()) ?: "*/*"
        for (pkg in listOf("com.whatsapp", "com.whatsapp.w4b")) {
            try {
                val uri = androidx.core.content.FileProvider.getUriForFile(app, app.packageName + ".eye", f)
                app.startActivity(
                    Intent(Intent.ACTION_SEND).setType(mime).setPackage(pkg).putExtra(Intent.EXTRA_STREAM, uri)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
                )
                return "WhatsApp khol rahi hun 📤 " + f.name + "\nChat chuno aur bhejne wala button dabao."
            } catch (e: Exception) {
                ErrorLog.record(app, "file-send", e)
            }
        }
        return "WhatsApp nahi khul paya 😕"
    }

    /** Folder ki nayi files chat mein dikhao (pakka), aur Files app bhi kholne ki koshish karo */
    private fun folder(app: Context, name: String): String {
        val dir = File(Environment.getExternalStorageDirectory(), name)
        val files = (dir.listFiles() ?: emptyArray()).filter { it.isFile && !it.name.startsWith(".") }
            .sortedByDescending { it.lastModified() }
        try {
            val doc = Uri.parse("content://com.android.externalstorage.documents/document/primary%3A" + name)
            app.startActivity(
                Intent(Intent.ACTION_VIEW).setDataAndType(doc, "vnd.android.document/directory")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (e: Exception) {
            ErrorLog.record(app, "folder-open", e)
        }
        if (files.isEmpty()) return name + " folder mein seedhi koi file nahi mili 🙂"
        val top = files.take(4)
        remember(FileCmdLogic.Act.OPEN, top)
        val lines = top.mapIndexed { i, f -> (i + 1).toString() + ". " + f.name }
        return name + " folder mein " + files.size + " file hain. Sabse nayi:\n" + lines.joinToString("\n") +
            "\nKholne ko bolo \"pehla wala\"."
    }

    private fun search(app: Context, words: List<String>): Pair<List<File>, Boolean> {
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
                    if (f.name != "Android" && f.name != "JarviTrash" && !f.name.startsWith(".")) queue.add(f)
                } else if (FileFindLogic.matches(f.name, words)) {
                    found.add(f)
                }
            }
        }
        return Pair(found, adhoora)
    }
    fun find(ctx: Context, text: String): String {
        val app = ctx.applicationContext
        val words = FileFindLogic.query(text) ?: return "Samajh nahi aaya kaunsi file 🙂"
        if (words.isEmpty()) return "Kaunsi file? Naam ke saath bolo, jaise \"meri resume file kahan hai\" 🙂"
        if (!allowed(app)) return askAccess(app)
        val (found, adhoora) = search(app, words)
        val note = if (adhoora) "\n(Time khatam hua, poora phone nahi dekh paayi.)" else ""
        if (found.isEmpty()) {
            return "\"" + words.joinToString(" ") + "\" naam ki file nahi mili 🙂 File ka naam angrezi mein likhkar dekho." + note
        }
        val top = found.sortedByDescending { it.lastModified() }.take(4)
        val main = Environment.getExternalStorageDirectory().path
        val lines = top.mapIndexed { i, f ->
            val folder = (f.parent ?: "").replace(main, "Phone")
            (i + 1).toString() + ". " + f.name + "\n   📁 " + folder + " (" + size(f.length()) + ")"
        }
        remember(FileCmdLogic.Act.OPEN, top)
        return found.size.toString() + " file mili 📄\n" + lines.joinToString("\n") + note + "\nKholne ko bolo \"pehla wala\"."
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
