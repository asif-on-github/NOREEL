package com.noreel.app.accessibility

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.core.app.NotificationCompat
import com.noreel.app.R

class NoReelAccessibilityService : AccessibilityService() {

    companion object {
        private const val TAG = "NoReelAccessibility"
        private const val PREFS_NAME = "noreel_prefs"
        private const val STATS_PREFS = "noreel_stats"

        // Social media package names
        private val TARGET_PACKAGES = setOf(
            "com.instagram.android",
            "com.google.android.youtube",
            "com.facebook.katana",
            "com.facebook.android",
            "com.zhiliaoapp.musically",        // TikTok
            "com.ss.android.ugc.trill",         // TikTok alternate
            "com.snapchat.android",
            "com.linkedin.android",
            "com.twitter.android",
            "com.x.android"
        )

        // Known Reels/Shorts UI resource IDs to detect
        private val REEL_RESOURCE_IDS = setOf(
            // Instagram
            "com.instagram.android:id/clips_viewer_view_pager",
            "com.instagram.android:id/reel_viewer_root",
            "com.instagram.android:id/clips_tab",
            "com.instagram.android:id/reels_tray_container",

            // YouTube Shorts
            "com.google.android.youtube:id/reel_watch_player",
            "com.google.android.youtube:id/shorts_container",
            "com.google.android.youtube:id/shorts_pivot_item",
            "com.google.android.youtube:id/reel_player_page_container",

            // Facebook Reels
            "com.facebook.katana:id/reels_video_container",
            "com.facebook.katana:id/reels_composer_button",

            // TikTok
            "com.zhiliaoapp.musically:id/feed_video_player_pager",
            "com.zhiliaoapp.musically:id/main_content_rv",

            // Snapchat Spotlight
            "com.snapchat.android:id/spotlight_feed_scroll_view",

            // LinkedIn Video
            "com.linkedin.android:id/video_dash_player_view",
        )

        // Content descriptions that indicate Reels UI
        private val REEL_CONTENT_DESCRIPTIONS = setOf(
            "Reels", "reel", "Shorts", "short", "Spotlight",
            "For You", "Following feed", "Video tab"
        )

        fun isEnabled(context: Context): Boolean {
            val enabledServices = android.provider.Settings.Secure.getString(
                context.contentResolver,
                android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            val componentName = "${context.packageName}/${NoReelAccessibilityService::class.java.name}"
            return enabledServices.contains(componentName)
        }
    }

    private var lastBlockedPackage: String? = null
    private var lastBlockedTime: Long = 0
    private val BLOCK_COOLDOWN_MS = 1500L  // Prevent rapid repeated blocking

    override fun onServiceConnected() {
        super.onServiceConnected()
        Log.d(TAG, "NOREEL Accessibility Service connected")

        // Configure service dynamically (backup to XML config)
        serviceInfo = serviceInfo.apply {
            eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or
                         AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED or
                         AccessibilityEvent.TYPE_VIEW_SCROLLED
            feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
            flags = AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS or
                    AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
            notificationTimeout = 100
            packageNames = TARGET_PACKAGES.toTypedArray()
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        event ?: return

        val packageName = event.packageName?.toString() ?: return

        // Check if protection is enabled
        if (!isProtectionEnabled()) return

        // Only process target apps
        if (packageName !in TARGET_PACKAGES) return

        // Check cooldown to prevent rapid re-blocking
        val now = System.currentTimeMillis()
        if (packageName == lastBlockedPackage && (now - lastBlockedTime) < BLOCK_COOLDOWN_MS) return

        // Scan the accessibility node tree for Reels content
        val rootNode = rootInActiveWindow ?: return

        if (detectReelsContent(rootNode, packageName)) {
            Log.d(TAG, "Reels detected in $packageName — blocking!")
            blockReels(packageName)
            lastBlockedPackage = packageName
            lastBlockedTime = now
        }

        rootNode.recycle()
    }

    private fun detectReelsContent(rootNode: AccessibilityNodeInfo, packageName: String): Boolean {
        // Check by resource ID (most reliable)
        for (resourceId in REEL_RESOURCE_IDS) {
            if (resourceId.startsWith(packageName)) {
                val nodes = rootNode.findAccessibilityNodeInfosByViewId(resourceId)
                if (nodes.isNotEmpty()) {
                    nodes.forEach { it.recycle() }
                    return true
                }
            }
        }

        // Check by content description (fallback)
        return scanNodeTree(rootNode, 0)
    }

    private fun scanNodeTree(node: AccessibilityNodeInfo, depth: Int): Boolean {
        if (depth > 8) return false  // Limit tree depth for performance

        // Check this node's content description
        val contentDesc = node.contentDescription?.toString() ?: ""
        val viewId = node.viewIdResourceName ?: ""

        // Check resource IDs
        if (REEL_RESOURCE_IDS.any { viewId.contains(it.substringAfter(":id/")) }) {
            return true
        }

        // Check content descriptions
        if (REEL_CONTENT_DESCRIPTIONS.any {
            contentDesc.contains(it, ignoreCase = true)
        }) {
            return true
        }

        // Recurse into children
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            if (scanNodeTree(child, depth + 1)) {
                child.recycle()
                return true
            }
            child.recycle()
        }

        return false
    }

    private fun blockReels(packageName: String) {
        // Increment blocked count
        incrementBlockCount()

        // Navigate back to exit Reels
        performGlobalAction(GLOBAL_ACTION_BACK)

        // Small delay then back again to ensure we exit the reels screen
        android.os.Handler(mainLooper).postDelayed({
            // Check if still in reels and back out again if needed
            val root = rootInActiveWindow
            if (root?.packageName?.toString() == packageName) {
                performGlobalAction(GLOBAL_ACTION_BACK)
            }
            root?.recycle()
        }, 300)
    }

    private fun incrementBlockCount() {
        val prefs = getSharedPreferences(STATS_PREFS, Context.MODE_PRIVATE)
        val today = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault())
            .format(java.util.Date())
        val lastDate = prefs.getString("last_date", "")

        val currentCount = if (lastDate == today) {
            prefs.getInt("blocked_today", 0)
        } else {
            0 // Reset count for new day
        }

        prefs.edit()
            .putInt("blocked_today", currentCount + 1)
            .putString("last_date", today)
            .putInt("blocked_total", prefs.getInt("blocked_total", 0) + 1)
            .apply()
    }

    private fun isProtectionEnabled(): Boolean {
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean("protection_enabled", true)
    }

    override fun onInterrupt() {
        Log.d(TAG, "NOREEL Accessibility Service interrupted")
    }

    override fun onDestroy() {
        super.onDestroy()
        Log.d(TAG, "NOREEL Accessibility Service destroyed")
    }
}
