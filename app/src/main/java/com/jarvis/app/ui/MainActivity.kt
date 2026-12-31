package com.jarvis.app

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.StatFs
import android.provider.Settings
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import org.json.JSONObject

/** Neon home screen: design assets/home/index.html mein hai, asli data aur button yahan se */
class MainActivity : AppCompatActivity() {

    private lateinit var web: WebView
    private var torchOn = false
    private val hidePet = Runnable { CommandHandler.petHidden(true) }

    private val pickFile = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            start(
                Intent(Intent.ACTION_VIEW)
                    .setDataAndType(uri, contentResolver.getType(uri))
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            )
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        useNeonThemeOnce()
        web = WebView(this)
        web.setBackgroundColor(AppTheme.current(this).bg1)
        web.settings.javaScriptEnabled = true
        // Sirf app ke andar ki file khulti hai, koi internet page nahi
        web.addJavascriptInterface(Bridge(), "Jarvis")
        web.loadUrl("file:///android_asset/home/index.html")
        setContentView(web)
    }

    private fun useNeonThemeOnce() {
        if (Prefs.int(this, "neon_home", 0) == 1) return
        AppTheme.setTheme(this, "jarvis")
        AppTheme.setStyle(this, "")
        AppTheme.clearWallpaper(this)
        Prefs.setInt(this, "neon_home", 1)
    }

    inner class Bridge {
        @JavascriptInterface
        fun open(name: String) {
            runOnUiThread { handle(name) }
        }

        @JavascriptInterface
        fun info(): String {
            val o = JSONObject()
            try {
                o.put("light", if (AppTheme.current(this@MainActivity).light) "1" else "0")
                val b = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                val level = b?.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) ?: 0
                val scale = b?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
                val plugged = (b?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0) != 0
                val temp = b?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
                o.put("bat", "" + (level * 100 / maxOf(scale, 1)) + "%")
                o.put("chg", if (plugged) "Charging" else "Not charging")
                o.put("temp", "" + (temp / 10) + "\u00B0C")

                val mi = ActivityManager.MemoryInfo()
                (getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(mi)
                val gb = 1073741824.0
                val used = (mi.totalMem - mi.availMem) / gb
                o.put("ram", String.format("%.1f GB", mi.totalMem / gb))
                o.put("used", String.format("RAM %.1f GB", used))
                o.put("mem", "" + ((mi.totalMem - mi.availMem) * 100 / maxOf(mi.totalMem, 1L)) + "%")

                val st = StatFs(Environment.getDataDirectory().path)
                o.put("sto", String.format("%.0f GB", st.availableBytes / gb))
                o.put("andr", Build.VERSION.RELEASE)
                o.put("dev", Build.MANUFACTURER)

                val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
                val nc = cm.getNetworkCapabilities(cm.activeNetwork)
                o.put("net", if (nc != null) "\u25CF Connected" else "\u25CB Offline")
                o.put(
                    "nett",
                    when {
                        nc == null -> "-"
                        nc.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
                        nc.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobile data"
                        else -> "Network"
                    }
                )
            } catch (e: Exception) {
                ErrorLog.record(this@MainActivity, "home-info", e)
            }
            return o.toString()
        }
    }

    private fun handle(name: String) {
        when (name) {
            "Mic" -> start(Intent(this, ChatActivity::class.java))
            "Settings" -> start(Intent(this, SettingsActivity::class.java))
            "Tools" -> start(Intent(this, FeaturesActivity::class.java))
            "Permissions" -> start(Intent(this, PermissionsActivity::class.java))
            "Apps" -> showApps()
            "Files" -> pickFile.launch("*/*")
            "Home" -> web.reload()
            "Wi-Fi" -> start(
                Intent(if (Build.VERSION.SDK_INT >= 29) Settings.Panel.ACTION_WIFI else Settings.ACTION_WIFI_SETTINGS)
            )
            "Bluetooth" -> start(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
            "Location" -> start(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
            "Sound" -> start(Intent(Settings.ACTION_SOUND_SETTINGS))
            "Airplane" -> start(Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS))
            "Torch" -> toggleTorch()
            "Theme" -> {
                AppTheme.toggle(this)
                recreate()
            }
        }
    }

    private fun start(i: Intent) {
        try {
            startActivity(i)
        } catch (e: Exception) {
            ErrorLog.record(this, "home-open", e)
            Toast.makeText(this, "Ye nahi khul paya", Toast.LENGTH_SHORT).show()
        }
    }

    private fun showApps() {
        val apps = CommandHandler.installedApps(this).sortedBy { it.first.lowercase() }
        AlertDialog.Builder(this)
            .setTitle("Apps")
            .setItems(apps.map { it.first }.toTypedArray()) { _, i ->
                val launch = packageManager.getLaunchIntentForPackage(apps[i].second)
                if (launch != null) start(launch)
            }
            .show()
    }

    private fun toggleTorch() {
        try {
            val cm = getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val id = cm.cameraIdList.first {
                cm.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
            torchOn = !torchOn
            cm.setTorchMode(id, torchOn)
        } catch (e: Exception) {
            ErrorLog.record(this, "torch", e)
        }
    }

    override fun onResume() {
        super.onResume()
        web.onResume()
        // Home par tairti ladki chhupao, taaki Quick Controls na dhake
        CommandHandler.petHidden(true)
        web.postDelayed(hidePet, 800)
        // Peeche wala background chhupa rehta hai, isliye band (battery)
        web.post { Skin.stopBg(this) }
        val floatingOn = getSharedPreferences("jarvis", MODE_PRIVATE).getBoolean("floating", true)
        if (floatingOn && Settings.canDrawOverlays(this)) {
            ContextCompat.startForegroundService(this, Intent(this, FloatingService::class.java))
        }
    }

    override fun onPause() {
        web.removeCallbacks(hidePet)
        CommandHandler.petHidden(false)
        web.onPause()
        super.onPause()
    }

    override fun onDestroy() {
        web.destroy()
        super.onDestroy()
    }
}
