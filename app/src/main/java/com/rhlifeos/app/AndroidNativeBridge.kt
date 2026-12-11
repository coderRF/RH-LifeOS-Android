package com.rhlifeos.app

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.webkit.JavascriptInterface
import android.widget.Toast
import org.json.JSONObject

class AndroidNativeBridge(private val ctx: Context) {
    @JavascriptInterface
    fun isAccessibilityEnabled(): Boolean = RHAccessibilityBridgeService.instance != null

    @JavascriptInterface
    fun openAccessibilitySettings() {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        ctx.startActivity(intent)
    }

    @JavascriptInterface
    fun openApp(packageOrName: String): Boolean {
        if (packageOrName.isBlank()) return false
        return try {
            val pm = ctx.packageManager
            var launchIntent = pm.getLaunchIntentForPackage(packageOrName)
            if (launchIntent == null) {
                val query = packageOrName.trim().lowercase()
                val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
                    addCategory(Intent.CATEGORY_LAUNCHER)
                }
                val apps = pm.queryIntentActivities(mainIntent, 0)
                val matched = apps.firstOrNull {
                    it.loadLabel(pm).toString().lowercase().contains(query) ||
                    it.activityInfo.packageName.lowercase().contains(query)
                }
                if (matched != null) {
                    launchIntent = pm.getLaunchIntentForPackage(matched.activityInfo.packageName)
                }
            }
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                ctx.startActivity(launchIntent)
                true
            } else false
        } catch (e: Exception) { false }
    }

    @JavascriptInterface
    fun executeStep(stepJson: String): Boolean {
        return try {
            val obj = JSONObject(stepJson)
            val action = obj.optString("action", "")
            val svc = RHAccessibilityBridgeService.instance
            when (action) {
                "OPEN_APP" -> openApp(obj.optString("package", obj.optString("app", "")))
                "OPEN_SETTINGS" -> { openAccessibilitySettings(); true }
                "GLOBAL_BACK" -> svc?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK) ?: false
                "GLOBAL_HOME" -> svc?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME) ?: false
                "SCROLL_DOWN" -> svc?.dispatchScroll(true) ?: false
                "SCROLL_UP" -> svc?.dispatchScroll(false) ?: false
                "CLICK_XY" -> svc?.dispatchTap(obj.optDouble("x", 540.0).toFloat(), obj.optDouble("y", 1200.0).toFloat()) ?: false
                "CLICK_TEXT" -> svc?.clickNodeByText(obj.optString("target", "")) ?: false
                "SEARCH_CONTACT", "TYPE_TEXT" -> svc?.typeIntoFocusedNode(obj.optString("query", obj.optString("text", ""))) ?: false
                else -> false
            }
        } catch (e: Exception) { false }
    }

    @JavascriptInterface
    fun performClickAt(x: Float, y: Float): Boolean {
        return RHAccessibilityBridgeService.instance?.dispatchTap(x, y) ?: false
    }

    @JavascriptInterface
    fun performGlobalBack(): Boolean {
        return RHAccessibilityBridgeService.instance?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK) ?: false
    }

    @JavascriptInterface
    fun saveBase64File(dataUrl: String, fileName: String) {
        try {
            val base64Data = dataUrl.substringAfter(",")
            val bytes = android.util.Base64.decode(base64Data, android.util.Base64.DEFAULT)
            val downloadsDir = android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS)
            val outFile = java.io.File(downloadsDir, fileName)
            java.io.FileOutputStream(outFile).use { it.write(bytes) }
            Toast.makeText(ctx, "Saved to Downloads: $fileName", Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            Toast.makeText(ctx, "Save failed: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    @JavascriptInterface
    fun reloadLiveSite() {
        if (ctx is MainActivity) {
            ctx.runOnUiThread {
                ctx.webView.clearCache(true)
                ctx.webView.reload()
            }
        }
    }

    @JavascriptInterface
    fun showToast(msg: String) {
        Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
    }
}