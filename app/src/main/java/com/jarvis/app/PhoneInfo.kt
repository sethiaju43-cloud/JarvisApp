package com.jarvis.app

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.StatFs
import java.util.Locale

/** Phone ki jaankari seedha phone se padhkar batao (bina AI ke, turant). (Naam PhoneInfo: DeviceInfo pehle se kisi aur kaam ki hai) */
object PhoneInfo {
    private fun gb(bytes: Long): String = String.format(Locale.ENGLISH, "%.1f GB", bytes / 1073741824.0)

    fun handle(context: Context, raw: String): String? {
        val kind = DeviceInfoLogic.parse(raw) ?: return null
        return try {
            when (kind) {
                InfoKind.STORAGE -> {
                    val st = StatFs(Environment.getDataDirectory().path)
                    val total = st.blockCountLong * st.blockSizeLong
                    val free = st.availableBlocksLong * st.blockSizeLong
                    val usedPct = if (total > 0) ((total - free) * 100 / total).toInt() else 0
                    "Storage: " + gb(free) + " khali hai (kul " + gb(total) + ", " + usedPct + "% use hua) 💾"
                }
                InfoKind.RAM -> {
                    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
                    val mi = ActivityManager.MemoryInfo()
                    am.getMemoryInfo(mi)
                    "RAM: " + gb(mi.availMem) + " khali hai (kul " + gb(mi.totalMem) + ") 🧠"
                }
                InfoKind.MODEL -> {
                    "Phone: " + Build.MANUFACTURER + " " + Build.MODEL + ", Android " + Build.VERSION.RELEASE +
                        " (API " + Build.VERSION.SDK_INT + ") 📱"
                }
            }
        } catch (e: Exception) {
            null
        }
    }
}
