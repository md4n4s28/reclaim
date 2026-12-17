package com.reclaim.app

import android.accessibilityservice.AccessibilityService
import android.app.ActivityManager
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.content.Context
import android.content.ComponentName
import android.app.admin.DevicePolicyManager

/**
 * ReclaimAccessibilityService — monitors browser URL bars for blocked content.
 *
 * When a blocked URL or adult keyword is detected:
 * 1. Shows a full-screen overlay using TYPE_ACCESSIBILITY_OVERLAY
 * 2. The overlay cannot be dismissed with Back button
 * 3. User must tap "Go Back" (which performs GLOBAL_ACTION_BACK) or "Open Reclaim"
 */
class ReclaimAccessibilityService : AccessibilityService() {

    companion object {
        const val TAG = "ReclaimA11y"
        private const val CACHE_REFRESH_MS = 60_000L // Refresh blocklist every 60s
        private const val DEBOUNCE_MS = 3_000L // 3-second debounce

        @Volatile
        var instance: ReclaimAccessibilityService? = null
            private set
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        initAntiCheatOverlay()
        WidgetDataHelper.updateAllReclaimWidgets(this)
        Log.d(TAG, "ReclaimAccessibilityService connected")
    }

    fun dismissAllOverlays() {
        removeAntiCheatOverlay()
        removeOverlay()
    }

    // Browser package → address bar view IDs
    private val browserAddressBarIds = mapOf(
        "com.android.chrome" to listOf(
            "com.android.chrome:id/url_bar",
            "com.android.chrome:id/omnibox_url_field"
        ),
        "org.mozilla.firefox" to listOf(
            "org.mozilla.firefox:id/mozac_browser_toolbar_url_view",
            "org.mozilla.firefox:id/url_bar_title"
        ),
        "com.brave.browser" to listOf(
            "com.brave.browser:id/url_bar"
        ),
        "com.sec.android.app.sbrowser" to listOf(
            "com.sec.android.app.sbrowser:id/location_bar_edit_text",
            "com.sec.android.app.sbrowser:id/url_bar_text"
        ),
        "com.opera.browser" to listOf(
            "com.opera.browser:id/url_field"
        ),
        "com.microsoft.emmx" to listOf(
            "com.microsoft.emmx:id/url_bar",
            "com.microsoft.emmx:id/url_bar_title"
        ),
        "com.duckduckgo.mobile.android" to listOf(
            "com.duckduckgo.mobile.android:id/omnibarTextInput"
        ),
        "com.opera.mini.native" to listOf(
            "com.opera.mini.native:id/url_field"
        ),
        // Add Snaptube support (Snaptube package is often com.snaptube.premium or com.lotus.videodownloader)
        "com.snaptube.premium" to listOf(
            "com.snaptube.premium:id/url_bar",
            "com.snaptube.premium:id/input_url"
        ),
        "com.lotus.videodownloader" to listOf(
            "com.lotus.videodownloader:id/url_bar",
            "com.lotus.videodownloader:id/input_url"
        )
    )

    private val supportedBrowserPackages = browserAddressBarIds.keys

    // Blocklist (loaded from SharedPrefs + defaults)
    private var blockedDomains = setOf<String>()
    private var blockedPackages = setOf<String>()
    private var lastCacheRefresh = 0L

    // Adult keywords for search/URL blocking - COMPREHENSIVE LIST
    private val adultKeywords = setOf(
        // Core adult content terms
        "porn", "pornography", "xxx", "adult video", "adult film",
        "hentai", "anime sex", "nude", "naked", "nsfw",
        "sex", "sexo", "seks", "seksi", "sesso",
        "sex video", "sex cam", "sex chat", "sex story", "sex site",
        "adult video", "adult content", "adult site",
        "sexvideo", "adultvideo", "adultfilm",

        // Adult sites and services
        "onlyfans", "chaturbate", "stripchat", "livejasmin",
        "brazzers", "bangbros", "pornhub", "xvideos", "xnxx",
        "xhamster", "redtube", "youporn", "spankbang", "beeg",
        "cam4", "myfreecams", "camsoda", "streamate",
        "fleshlight", "dildo", "vibrator", "adult toys",

        // Sexual acts
        "fap", "masturbation", "minx", "milf", "gloryhole",
        "creampie", "gangbang", "orgy", "threesome", "foursome",
        "prostitute", "escort", "hooker", "whore",

        // Beastiality and illegal content
        "bestiality", "zoophilia", "zoosex", "animal sex",
        "child", "underage", "minor", "cp", "teen porn",

        // Webcam and cam sites
        "camgirl", "camboy", "webcam", "live sex", "sexcam",
        "cam chat", "live cam", "webcam girl",

        // Erotic content
        "erotic", "erotica", "literotica", "xxx manga",
        "doujinshi", "rule34", "r34", "hentai manga",

        // Other adult services
        "massage", "happy ending", "happyending", "massage parlor",
        "escort service",

        // Asian adult content (common searches)
        "jav", "japanese porn", "korean porn",
        "thai porn", "indian sex", "desi porn",

        // Incest content
        "incest", "family sex", "mom son", "sister brother",
        "taboo", "forbidden",

        // Other variations
        "boobs", "tits", "naked girl",
        "naked man", "nude photo", "nude video", "nude pic",
        "topless", "playboy", "penthouse", "hustler",

        // TeraBox & mirror / redirection services
        "terabox", "1024tera", "1024terabox", "nephobox", "mirrobox",
        "momerybox", "freeterabox", "4funbox", "tibibox", "dubox",
        "teraboxapp", "teraboxlink", "teraboxurl", "teraboxshare",
        "terasharelink", "terafileshare"
    )


    // Overlay state
    private var overlayView: View? = null
    private var isOverlayShowing = false
    private var isOverlayStayInAppMode = false
    private var lastBlockedTime = 0L
    private var lastTelegramBackTime = 0L
    private val handler = Handler(Looper.getMainLooper())
    private var currentBlockedPackage = ""
    private var blockAttemptCount = 0

    // Prevent cheating
    private val systemSettingsPackages = listOf(
        "com.android.settings",
        "com.android.packageinstaller",
        "com.google.android.packageinstaller",
        "com.samsung.android.packageinstaller",
        "com.samsung.android.settings",
        "com.miui.securitycenter",
        "com.coloros.securitycenter"
    )

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        event ?: return
        val pkg = event.packageName?.toString() ?: return

        // If Reclaim itself is active, immediately remove any leftover overlays to prevent black screens!
        if (pkg == packageName) {
            removeAntiCheatOverlay()
            removeOverlay()
            return
        }

        // 1. FAST PATH: MONITOR SYSTEM SETTINGS FIRST (0ms latency, before any blocklist checks)
        if (pkg.contains("settings") || pkg.contains("packageinstaller") || pkg in systemSettingsPackages) {
            monitorSettingsForCheating(event)
            return
        }

        // Always check and refresh blocklist/package lists from SharedPreferences
        refreshBlocklistIfNeeded()

        // Check package level app blocker first (includes permanent built-in blocks like TeraBox)
        if (isBlockedPackage(pkg)) {
            Log.e(TAG, "🛑 APP BLOCKED: $pkg")
            showBlockingOverlay()
            performGlobalAction(GLOBAL_ACTION_BACK)
            performGlobalAction(GLOBAL_ACTION_HOME)
            killBackgroundPackage(pkg)
            return
        }

        val isTelegram = isTelegramPackage(pkg)

        // 2. FAST PATH: Telegram surgical channel / bot / Mini App / redirect blocker
        // Never closes Telegram app itself — only backs out of adult channels, bots, and private invite funnels
        if (isTelegram) {
            monitorTelegramForAdultAndRedirects(event, pkg)
            return
        }

        val isKnownBrowser = pkg in supportedBrowserPackages
        val isLikelyBrowserOrMedia = isKnownBrowser ||
                pkg.contains("browser") ||
                pkg.contains("downloader") ||
                pkg.contains("snaptube") ||
                pkg.contains("videoder") ||
                pkg.contains("tube") ||
                pkg.contains("webview")

        // 3. Check URL bar / node tree for blocked domains, keywords, or redirect URLs
        val url = extractUrl(event, pkg) ?: ""
        if (url.isNotBlank() && isBlocked(url)) {
            triggerBlocking(pkg, "URL: $url")
            return
        }

        // 4. Scan screen nodes for adult/TeraBox/Telegram-channel keywords/redirects if inside a browser, WebView, chooser, or search engine
        val rootNode = rootInActiveWindow ?: event.source
        if (rootNode != null) {
            val isRedirectOrChooser = isIntentChooserOrStore(pkg) || hasWebViewNode(rootNode)
            val isTelegramWeb = isTelegramWebUrl(url)
            if (isTelegramWeb && isTelegramWebScreenBlocked(rootNode)) {
                triggerBlocking(pkg, "Telegram Web adult/redirect channel detected")
                return
            }
            if (isSearchEngineUrl(url) || isLikelyBrowserOrMedia || isRedirectOrChooser || isBlocked(url)) {
                if (scanNodeForCriticalKeywords(rootNode, isRedirectOrChooser && !isLikelyBrowserOrMedia, pkg)) {
                    triggerBlocking(pkg, "Screen Keyword or Redirect detected")
                    return
                }
            }
        }
    }

    private fun isSearchEngineUrl(url: String): Boolean {
        val lower = url.lowercase()
        return lower.contains("google.com/search") || 
               lower.contains("duckduckgo.com") || 
               lower.contains("bing.com/search") ||
               lower.contains("search.yahoo.com")
    }

    // Anti-cheat overlay state (Pre-created for 0ms latency)
    private var antiCheatOverlayView: View? = null
    private var isAntiCheatOverlayAttached = false
    private val windowManager by lazy { getSystemService(Context.WINDOW_SERVICE) as WindowManager }

    private val autoDismissAntiCheatRunnable = Runnable {
        removeAntiCheatOverlay()
    }

    private fun initAntiCheatOverlay() {
        if (antiCheatOverlayView != null) return
        try {
            antiCheatOverlayView = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setBackgroundColor(Color.parseColor("#F50B0F19")) // 96% opaque dark background
                isClickable = true
                isFocusable = true
                setOnTouchListener { _, _ -> true } // Block 100% of touches immediately!
                setPadding(dpToPx(32), dpToPx(32), dpToPx(32), dpToPx(32))

                val iconView = ImageView(this@ReclaimAccessibilityService).apply {
                    setImageResource(android.R.drawable.ic_dialog_alert)
                    setColorFilter(Color.parseColor("#EF4444"))
                    layoutParams = LinearLayout.LayoutParams(dpToPx(72), dpToPx(72)).apply {
                        bottomMargin = dpToPx(20)
                    }
                }
                addView(iconView)

                val titleView = TextView(this@ReclaimAccessibilityService).apply {
                    text = "🛡️ Reclaim Security Lockout"
                    setTextColor(Color.WHITE)
                    textSize = 22f
                    typeface = Typeface.DEFAULT_BOLD
                    gravity = Gravity.CENTER
                }
                addView(titleView)

                val subtitleView = TextView(this@ReclaimAccessibilityService).apply {
                    text = "Access to Reclaim protection settings is locked to preserve your commitment."
                    setTextColor(Color.parseColor("#9CA3AF"))
                    textSize = 14f
                    gravity = Gravity.CENTER
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = dpToPx(12) }
                }
                addView(subtitleView)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error initializing anti-cheat overlay", e)
        }
    }

    private fun showAntiCheatOverlayInstant() {
        try {
            if (isAntiCheatOverlayAttached && antiCheatOverlayView != null) return

            if (antiCheatOverlayView == null) {
                initAntiCheatOverlay()
            }
            val view = antiCheatOverlayView ?: return

            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                        WindowManager.LayoutParams.FLAG_FULLSCREEN or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                        WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.CENTER
            }

            // Attach view SYNCHRONOUSLY at 0ms delay on main thread!
            windowManager.addView(view, params)
            isAntiCheatOverlayAttached = true

            handler.removeCallbacks(autoDismissAntiCheatRunnable)
            handler.postDelayed(autoDismissAntiCheatRunnable, 1800L)
        } catch (e: Exception) {
            Log.e(TAG, "Error showing instant anti-cheat overlay", e)
        }
    }

    private fun removeAntiCheatOverlay() {
        try {
            if (isAntiCheatOverlayAttached && antiCheatOverlayView != null) {
                windowManager.removeView(antiCheatOverlayView)
                isAntiCheatOverlayAttached = false
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error removing anti-cheat overlay", e)
            isAntiCheatOverlayAttached = false
        }
    }

    /**
     * Prevent user from disabling Private DNS, Accessibility service, or Device Admin for Reclaim.
     * Surgically targets ONLY Reclaim settings (NOT the main Accessibility list or other apps).
     */
    private fun monitorSettingsForCheating(event: AccessibilityEvent) {
        // 1. FAST INTERCEPT: User tapped/clicked on "Reclaim" row in Settings/Accessibility list
        if (isClickTargetingReclaim(event)) {
            Log.e(TAG, "🛡️ RECLAIM CHEAT: Intercepted click on Reclaim in Settings list")
            // Instantly display touch-blocking overlay FIRST (synchronous, 0ms)
            showAntiCheatOverlayInstant()
            performGlobalAction(GLOBAL_ACTION_BACK)
            performGlobalAction(GLOBAL_ACTION_HOME)
            killSettingsProcesses()
            reopenReclaimApp()
            return
        }

        val rootNode = rootInActiveWindow ?: event.source ?: return

        // 2. FAST CHECK: Confirmation dialog popup trying to disable/stop Reclaim
        if (dismissConfirmationDialogIfTargetingReclaim(rootNode)) {
            Log.e(TAG, "🛡️ RECLAIM CHEAT: Deactivation dialog dismissed")
            showAntiCheatOverlayInstant()
            performGlobalAction(GLOBAL_ACTION_BACK)
            performGlobalAction(GLOBAL_ACTION_HOME)
            killSettingsProcesses()
            reopenReclaimApp()
            return
        }

        // 3. FAST CHECK: Sub-page / App Info / Device Admin deactivation detected
        if (containsReclaimCheatAttempt(rootNode, event)) {
            Log.e(TAG, "🛡️ RECLAIM CHEAT: Subpage detected - instant lockout")
            showAntiCheatOverlayInstant()
            performGlobalAction(GLOBAL_ACTION_BACK)
            performGlobalAction(GLOBAL_ACTION_HOME)
            killSettingsProcesses()
            reopenReclaimApp()
            return
        }
    }

    private fun isClickTargetingReclaim(event: AccessibilityEvent): Boolean {
        if (event.eventType != AccessibilityEvent.TYPE_VIEW_CLICKED &&
            event.eventType != AccessibilityEvent.TYPE_VIEW_SELECTED) {
            return false
        }

        // 1. Allow clicking category/folder headers (e.g. "Downloaded apps" folder)
        val eventTextJoined = event.text.joinToString(" ").lowercase()
        if (eventTextJoined.contains("downloaded apps") ||
            eventTextJoined.contains("downloaded services") ||
            eventTextJoined.contains("installed apps") ||
            eventTextJoined.contains("installed services") ||
            eventTextJoined.contains("accessibility menu")
        ) {
            return false
        }

        // 2. Direct event text check
        for (t in event.text) {
            val s = t?.toString()?.lowercase() ?: ""
            if (s == "reclaim" || s.startsWith("reclaim ") || s.contains("reclaim protection service")) {
                return true
            }
        }

        // 3. Direct event content description
        event.contentDescription?.let {
            val d = it.toString().lowercase()
            if (d == "reclaim" || d.startsWith("reclaim ") || d.contains("reclaim protection service")) {
                return true
            }
        }

        // 4. Inspect event source node (the clicked preference row or title)
        event.source?.let { node ->
            // Check android:id/title directly
            val titleNodes = node.findAccessibilityNodeInfosByViewId("android:id/title")
            for (tn in titleNodes) {
                val tText = tn.text?.toString()?.lowercase() ?: ""
                if (tText.contains("reclaim")) {
                    return true
                }
            }

            // Direct node text
            val directText = node.text?.toString()?.lowercase() ?: ""
            if (directText == "reclaim" || directText.startsWith("reclaim ") || directText.contains("reclaim protection service")) {
                return true
            }

            // Child text in preference row
            val matches = node.findAccessibilityNodeInfosByText("Reclaim")
            if (matches.isNotEmpty()) {
                val nodeDesc = node.text?.toString()?.lowercase() ?: ""
                if (!nodeDesc.contains("downloaded") && !nodeDesc.contains("installed")) {
                    return true
                }
            }
        }

        return false
    }

    private fun dismissConfirmationDialogIfTargetingReclaim(rootNode: AccessibilityNodeInfo): Boolean {
        try {
            val reclaimNodes = rootNode.findAccessibilityNodeInfosByText("Reclaim")
            if (reclaimNodes.isEmpty()) return false

            val stopNodes = rootNode.findAccessibilityNodeInfosByText("Stop") +
                            rootNode.findAccessibilityNodeInfosByText("Turn off") +
                            rootNode.findAccessibilityNodeInfosByText("Disable")
            val cancelNodes = rootNode.findAccessibilityNodeInfosByViewId("android:id/button2")

            if (cancelNodes.isNotEmpty() || stopNodes.isNotEmpty()) {
                // Show touch-blocking overlay instantly to block any finger tap on "Stop"
                showAntiCheatOverlayInstant()

                // Click cancel button programmatically
                for (btn in cancelNodes) {
                    if (btn.isClickable) {
                        btn.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                        break
                    }
                }
                return true
            }
        } catch (_: Exception) {}
        return false
    }

    private fun containsReclaimCheatAttempt(rootNode: AccessibilityNodeInfo, event: AccessibilityEvent): Boolean {
        try {
            // Fast exit: if "Reclaim" is nowhere on screen, not Reclaim settings
            val reclaimNodes = rootNode.findAccessibilityNodeInfosByText("Reclaim")
            if (reclaimNodes.isEmpty()) return false

            // Check 1: Unique service description string (only on Reclaim subpage!)
            if (rootNode.findAccessibilityNodeInfosByText("Reclaim monitors browser activity").isNotEmpty()) {
                return true
            }

            // Check 2: Toggle switch labels
            val toggleLabels = rootNode.findAccessibilityNodeInfosByText("Use Reclaim") +
                               rootNode.findAccessibilityNodeInfosByText("Allow Reclaim") +
                               rootNode.findAccessibilityNodeInfosByText("Reclaim shortcut")
            if (toggleLabels.isNotEmpty()) {
                return true
            }

            // Check 3: App Info page (Uninstall / Force Stop)
            val uninstallNodes = rootNode.findAccessibilityNodeInfosByText("Uninstall")
            val forceStopNodes = rootNode.findAccessibilityNodeInfosByText("Force stop")
            if (uninstallNodes.isNotEmpty() || forceStopNodes.isNotEmpty()) {
                return true
            }

            // Check 4: Device Admin deactivation
            val dpm = getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
            val adminComponent = ComponentName(applicationContext, ReclaimDeviceAdminReceiver::class.java)
            val isAdminActive = dpm.isAdminActive(adminComponent)

            // Allow initial activation of device admin when NOT yet active
            val isInitialAdminActivation = !isAdminActive &&
                (rootNode.findAccessibilityNodeInfosByText("Activate this device admin").isNotEmpty() ||
                 rootNode.findAccessibilityNodeInfosByText("Activate this device app").isNotEmpty())

            if (isInitialAdminActivation) {
                return false
            }

            val deactivateAdmin = rootNode.findAccessibilityNodeInfosByText("Deactivate this device admin") +
                                  rootNode.findAccessibilityNodeInfosByText("Deactivate device admin") +
                                  rootNode.findAccessibilityNodeInfosByText("Remove device admin")
            if (deactivateAdmin.isNotEmpty()) {
                return true
            }

            // Check 5: Class name from event
            val className = event.className?.toString()?.lowercase() ?: ""
            if (className.contains("toggleaccessibilityservicepreferencefragment") ||
                className.contains("accessibilityservicewarningsummary") ||
                className.contains("installedappdetail")) {
                return true
            }

            // Check 6: Check if we are on the main Accessibility list (has other services)
            val isMainList = rootNode.findAccessibilityNodeInfosByText("TalkBack").isNotEmpty() ||
                             rootNode.findAccessibilityNodeInfosByText("Select to Speak").isNotEmpty() ||
                             rootNode.findAccessibilityNodeInfosByText("Switch Access").isNotEmpty() ||
                             rootNode.findAccessibilityNodeInfosByText("Accessibility Menu").isNotEmpty() ||
                             rootNode.findAccessibilityNodeInfosByText("Downloaded apps").isNotEmpty() ||
                             rootNode.findAccessibilityNodeInfosByText("Downloaded services").isNotEmpty() ||
                             rootNode.findAccessibilityNodeInfosByText("Installed services").isNotEmpty()

            if (!isMainList) {
                // Not the main list! If a switch widget is present, it's Reclaim's toggle sub-page!
                val switches = rootNode.findAccessibilityNodeInfosByViewId("android:id/switch_widget") +
                               rootNode.findAccessibilityNodeInfosByViewId("com.android.settings:id/switch_widget")
                if (switches.isNotEmpty()) {
                    return true
                }
            }
        } catch (_: Exception) {}
        return false
    }

    private fun killSettingsProcesses() {
        try {
            val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            am.killBackgroundProcesses("com.android.settings")
            am.killBackgroundProcesses("com.google.android.settings")
            am.killBackgroundProcesses("com.samsung.android.settings")
            am.killBackgroundProcesses("com.miui.securitycenter")
            am.killBackgroundProcesses("com.coloros.securitycenter")
            am.killBackgroundProcesses("com.android.packageinstaller")
            am.killBackgroundProcesses("com.google.android.packageinstaller")
            am.killBackgroundProcesses("com.samsung.android.packageinstaller")
        } catch (e: Exception) {
            Log.e(TAG, "Error killing settings processes", e)
        }
    }

    private fun reopenReclaimApp() {
        try {
            val intent = packageManager.getLaunchIntentForPackage(packageName)?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            }
            intent?.let { startActivity(it) }
        } catch (e: Exception) {
            Log.e(TAG, "Error launching Reclaim app", e)
        }
    }

    private fun dpToPx(dp: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP, dp.toFloat(), resources.displayMetrics
        ).toInt()
    }

    private fun triggerBlocking(pkg: String, reason: String) {
        val now = System.currentTimeMillis()
        if (now - lastBlockedTime < 1000L) return
        lastBlockedTime = now

        Log.e(TAG, "🚨 BLOCKED CONTENT: $reason in $pkg")
        currentBlockedPackage = pkg
        
        // 1. Instantly fire Back action to cancel navigation or exit video player
        performGlobalAction(GLOBAL_ACTION_BACK)

        // 2. Show the non-dismissible blocking overlay
        showBlockingOverlay()

        // 3. Optional: redirect external browsers to recovery blog, or go home for in-app browsers
        try {
            val intent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://easypeasymethod.org/")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            if (supportedBrowserPackages.contains(pkg)) {
                intent.setPackage(pkg)
            }
            startActivity(intent)
        } catch (_: Exception) {
            performGlobalAction(GLOBAL_ACTION_HOME)
        }
    }

    private fun isBlockedPackage(pkg: String): Boolean {
        val lower = pkg.lowercase()
        if (lower == packageName.lowercase()) return false
        if (blockedPackages.contains(lower) || DEFAULT_BLOCKED_PACKAGES.contains(lower)) {
            return true
        }
        return BLOCKED_PACKAGE_TOKENS.any { lower.contains(it) }
    }

    private fun killBackgroundPackage(pkg: String) {
        try {
            val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            am.killBackgroundProcesses(pkg)
        } catch (_: Exception) {}
    }

    private fun isIntentChooserOrStore(pkg: String): Boolean {
        val lower = pkg.lowercase()
        return lower == "android" ||
                lower.contains("intentresolver") ||
                lower.contains("resolver") ||
                lower == "com.android.vending"
    }

    private fun hasWebViewNode(node: AccessibilityNodeInfo?, depth: Int = 0): Boolean {
        if (node == null || depth > 8) return false
        try {
            val cls = node.className?.toString()?.lowercase() ?: ""
            if (cls.contains("webview") || cls.contains("customtab")) {
                return true
            }
            for (i in 0 until minOf(node.childCount, 20)) {
                if (hasWebViewNode(node.getChild(i), depth + 1)) return true
            }
        } catch (_: Exception) {}
        return false
    }

    private fun scanNodeForCriticalKeywords(
        node: AccessibilityNodeInfo?,
        redirectOrChooserOnly: Boolean = false,
        pkg: String = ""
    ): Boolean {
        node ?: return false
        try {
            if (pkg.equals("com.android.vending", ignoreCase = true)) {
                // Only block TeraBox app listing/redirect on Play Store, not unrelated Play Store pages
                val hasTeraBox = node.findAccessibilityNodeInfosByText("TeraBox").isNotEmpty() ||
                        node.findAccessibilityNodeInfosByText("DuBox").isNotEmpty()
                if (hasTeraBox) {
                    val isTeraBoxListing = node.findAccessibilityNodeInfosByText("Flextech").isNotEmpty() ||
                            node.findAccessibilityNodeInfosByText("1024GB").isNotEmpty() ||
                            node.findAccessibilityNodeInfosByText("Cloud Storage").isNotEmpty()
                    if (isTeraBoxListing) return true
                }
                return false
            }

            val text = node.text?.toString()
            val contentDesc = node.contentDescription?.toString()

            val combinedText = "${text ?: ""} ${contentDesc ?: ""}".lowercase()

            if (combinedText.isNotBlank()) {
                val redirectKeywords = listOf(
                    "open in terabox", "download with terabox", "download via terabox",
                    "view in terabox", "continue to terabox", "get terabox",
                    "teraboxapp", "terabox.com", "1024tera", "1024terabox",
                    "nephobox", "mirrobox", "momerybox", "freeterabox",
                    "4funbox", "tibibox", "terasharelink", "terafileshare",
                    "teraboxlink", "teraboxurl", "teraboxshare", "terabox downloader",
                    "terabox player", "dubox://"
                )

                if (redirectKeywords.any { combinedText.contains(it) }) {
                    return true
                }

                if (!redirectOrChooserOnly) {
                    // High-confidence keywords that indicate adult content or TeraBox portals
                    val severeKeywords = listOf(
                        "pornhub", "xvideos", "xnxx", "xhamster", "brazzers",
                        "bangbros", "porn video", "sex video", "adult video",
                        "free porn", "hentai video", "xxx video",
                        "terabox"
                    )

                    if (severeKeywords.any { combinedText.contains(it) }) {
                        return true
                    }
                } else if (isIntentChooserOrStore(pkg) && combinedText.contains("terabox")) {
                    return true
                }
            }

            for (i in 0 until node.childCount) {
                if (scanNodeForCriticalKeywords(node.getChild(i), redirectOrChooserOnly, pkg)) return true
            }
        } catch (_: Exception) {}
        return false
    }

    private fun refreshBlocklistIfNeeded() {
        val now = System.currentTimeMillis()
        // Always reload packages from prefs to get immediate sync when updated in UI,
        // and reload domains according to cache refresh interval.
        try {
            val prefs = getSharedPreferences("reclaim_blocklist", MODE_PRIVATE)
            blockedPackages = prefs.getStringSet("blocked_packages", emptySet()) ?: emptySet()
        } catch (_: Exception) {}

        if (now - lastCacheRefresh > CACHE_REFRESH_MS || blockedDomains.isEmpty()) {
            loadBlocklist()
            lastCacheRefresh = now
        }
    }

    private fun loadBlocklist() {
        try {
            val prefs = getSharedPreferences("reclaim_blocklist", MODE_PRIVATE)
            val domains = prefs.getStringSet("blocked_domains", emptySet()) ?: emptySet()
            blockedDomains = domains + DEFAULT_DOMAINS
            blockedPackages = prefs.getStringSet("blocked_packages", emptySet()) ?: emptySet()
            Log.d(TAG, "Loaded ${blockedDomains.size} blocked domains and ${blockedPackages.size} blocked packages")
        } catch (e: Exception) {
            Log.e(TAG, "Error loading blocklist", e)
            blockedDomains = DEFAULT_DOMAINS
            blockedPackages = emptySet()
        }
    }

    /**
     * Extract URL text from browser address bar.
     * Tries known view IDs first, then falls back to recursive text search.
     */
    private fun extractUrl(event: AccessibilityEvent, packageName: String): String? {
        val rootNode = rootInActiveWindow ?: event.source ?: return null

        // Try known address bar IDs for this browser
        val viewIds = browserAddressBarIds[packageName] ?: emptyList()
        for (viewId in viewIds) {
            try {
                val nodes = rootNode.findAccessibilityNodeInfosByViewId(viewId)
                if (nodes.isNotEmpty()) {
                    val text = nodes[0].text?.toString()
                    if (!text.isNullOrBlank()) return text
                }
            } catch (_: Exception) {}
        }

        // Try extracting text from the event itself if relevant
        val eventText = event.text?.joinToString(" ")
        if (!eventText.isNullOrBlank() && looksLikeUrlOrSearch(eventText)) {
            return eventText
        }

        // Fallback: search the node tree
        return findUrlInNodeTree(rootNode)
    }

    private fun looksLikeUrlOrSearch(text: String): Boolean {
        val lower = text.lowercase()
        return lower.contains(".com") || lower.contains(".org") ||
                lower.contains(".net") || lower.contains(".tv") ||
                lower.contains(".desi") || lower.contains(".press") ||
                lower.contains(".xxx") || lower.contains(".site") ||
                lower.contains(".app") || lower.contains(".fun") ||
                lower.contains(".link") || lower.contains(".co") ||
                lower.contains(".in") || lower.contains(".me") ||
                lower.contains(".io") || lower.contains(".xyz") ||
                lower.contains(".cc") || lower.contains(".club") ||
                lower.contains(".to") || lower.contains("://") ||
                lower.contains("www.") || lower.contains("http") ||
                lower.contains("search?") || lower.contains("query=") ||
                lower.contains("?q=") || lower.contains("google.com/search") ||
                lower.contains("terabox") || lower.contains("1024tera") ||
                lower.contains("nephobox") || lower.contains("mirrobox") ||
                lower.contains("momerybox") || lower.contains("4funbox") ||
                lower.contains("freeterabox") || lower.contains("tibibox") ||
                lower.contains("terashare") || lower.contains("terafileshare") ||
                lower.contains("dubox")
    }

    /**
     * Recursively search the accessibility node tree for URL-like text.
     * Prioritizes any blocked/redirect URL so an earlier benign URL cannot shadow it.
     */
    private fun findUrlInNodeTree(node: AccessibilityNodeInfo?, depth: Int = 0): String? {
        if (node == null || depth > 14) return null
        var firstCandidate: String? = null
        try {
            val text = node.text?.toString()
            if (!text.isNullOrBlank() && looksLikeUrlOrSearch(text)) {
                if (isBlocked(text)) return text
                firstCandidate = text
            }

            val desc = node.contentDescription?.toString()
            if (!desc.isNullOrBlank() && looksLikeUrlOrSearch(desc)) {
                if (isBlocked(desc)) return desc
                if (firstCandidate == null) firstCandidate = desc
            }

            for (i in 0 until node.childCount) {
                val child = node.getChild(i)
                val result = findUrlInNodeTree(child, depth + 1)
                if (result != null) {
                    if (isBlocked(result)) return result
                    if (firstCandidate == null) firstCandidate = result
                }
            }
        } catch (_: Exception) {}
        return firstCandidate
    }

    private fun decodeUrlSafely(raw: String): String {
        var current = raw
        repeat(2) {
            try {
                val decoded = java.net.URLDecoder.decode(current, "UTF-8")
                if (decoded == current) return current
                current = decoded
            } catch (_: Exception) {
                return current
            }
        }
        return current
    }

    /**
     * Check if a URL, redirect target, or search text should be blocked.
     * Refined to prevent false positives like 'nanni pari college'.
     */
    private fun isBlocked(url: String): Boolean {
        val lower = url.lowercase().trim()
        val decodedLower = decodeUrlSafely(lower).lowercase().trim()

        // 1. Check search queries with adult or TeraBox keywords
        val searchPatterns = listOf(
            Regex("search[?&].*q=([^&]*)"),
            Regex("[?&]q=([^&]*)"),
            Regex("search[?&]p=([^&]*)"),
            Regex("query=([^&]*)"),
            Regex("keyword=([^&]*)")
        )

        for (pattern in searchPatterns) {
            val match = pattern.find(lower)
            if (match != null) {
                try {
                    val searchTerm = java.net.URLDecoder.decode(match.groupValues.getOrNull(1) ?: "", "UTF-8")
                    // Exact/boundary keyword matching to avoid matching substrings like "sex" in "unisex" or "college" in adult college queries
                    val searchWords = searchTerm.lowercase().split(Regex("\\s+"))
                    if (searchWords.any { word -> adultKeywords.contains(word) }) {
                        Log.e(TAG, "🚨 ADULT SEARCH DETECTED: $searchTerm")
                        return true
                    }
                } catch (_: Exception) {}
            }
        }

        // 2. Clean URL for domain matching
        val domain = lower
            .removePrefix("https://")
            .removePrefix("http://")
            .removePrefix("www.")
            .split("/")[0]
            .split("?")[0]
            .split(":")[0]

        // 3. Robust wildcard and root brand matching for adult brands, mirrors, and TeraBox/redirect links
        val brandWildcards = listOf(
            "xhamster", "pornhub", "xnxx", "xvideos", "redtube", "youporn",
            "spankbang", "beeg", "brazzers", "bangbros", "eporner", "tube8",
            "tnaflix", "thumbzilla", "chaturbate", "stripchat", "onlyfans",
            "xhvid", "xhcdn", "x-hamster",
            // TeraBox & mirror / redirection domains & deep links
            "terabox", "1024tera", "nephobox", "mirrobox", "momerybox",
            "freeterabox", "4funbox", "tibibox", "terasharelink", "terafileshare",
            "teraboxlink", "teraboxurl", "teraboxshare", "teradl",
            "dubox.com", "dubox.drive", "dubox://", "gibbig.com"
        )
        if (brandWildcards.any {
                domain.contains(it) || lower.contains(it) || decodedLower.contains(it)
            }) {
            Log.e(TAG, "🚨 BRAND/TERABOX WILDCARD BLOCKED: $domain")
            return true
        }

        // 4. Check domain blocklist (both direct domain and decoded redirect target URLs)
        if (blockedDomains.any { blocked ->
                domain == blocked || domain.endsWith(".$blocked") ||
                        decodedLower.contains("://$blocked") ||
                        decodedLower.contains("://www.$blocked") ||
                        decodedLower.contains(".$blocked/")
            }) {
            Log.e(TAG, "🚨 BLOCKLIST DOMAIN OR REDIRECT BLOCKED: $domain")
            return true
        }

        // 5. Telegram URL slug & redirect check (allows clean t.me & web.telegram.org, blocks adult/redirect channels)
        if (isTelegramWebUrl(lower) || lower.startsWith("tg://")) {
            val normalizedSlug = decodedLower.replace('_', ' ').replace('-', ' ')
            if (isTelegramAdultText(normalizedSlug, isUrlOrQuery = true)) {
                Log.e(TAG, "🚨 TELEGRAM ADULT/REDIRECT URL BLOCKED: $url")
                return true
            }
        }

        // 6. Keyword match in entire URL (check for standalone words to prevent blocking news/educational resources)
        val criticalKeywords = listOf("porn", "hentai", "sexvideo", "adultvideo", "sexcam")
        return criticalKeywords.any { kw ->
            val regex = Regex("(?<![a-z0-9])${kw}(?![a-z0-9])")
            regex.containsMatchIn(lower)
        }
    }

    // ──────────────────── Telegram Surgical Channel & Redirect Layer ────────────────────

    private val TELEGRAM_PACKAGES = setOf(
        "org.telegram.messenger",
        "org.telegram.messenger.web",
        "org.telegram.messenger.beta",
        "org.thunderdog.challegram",
        "org.telegram.plus",
        "tw.nekomimi.nekogram",
        "nekox.messenger",
        "org.vidogram.messenger",
        "com.ime.android",
        "app.nicegram",
        "com.nicegram.app",
        "it.owlgram.android",
        "com.radolyn.ayugram"
    )

    private fun isTelegramPackage(pkg: String): Boolean {
        val lower = pkg.lowercase()
        return lower in TELEGRAM_PACKAGES ||
                lower.contains("telegram") ||
                lower.contains("challegram") ||
                lower.contains("nekogram")
    }

    private fun isTelegramWebUrl(url: String): Boolean {
        val lower = url.lowercase()
        return lower.contains("t.me/") ||
                lower.startsWith("t.me") ||
                lower.contains("telegram.me") ||
                lower.contains("telegram.dog") ||
                lower.contains("web.telegram.org")
    }

    private data class TelegramScreenSnapshot(
        val combinedText: String,
        val editTextQuery: String,
        val hasWebView: Boolean,
        val hasJoinSheet: Boolean,
        val hasChannelOrBotUi: Boolean
    )

    private fun collectTelegramSnapshot(rootNode: AccessibilityNodeInfo): TelegramScreenSnapshot {
        val textBuilder = StringBuilder()
        val editBuilder = StringBuilder()
        var hasWebView = false
        var hasJoinSheet = false
        var hasChannelOrBotUi = false
        var visited = 0
        val maxNodes = 140

        fun walk(node: AccessibilityNodeInfo?, depth: Int) {
            if (node == null || depth > 12 || visited >= maxNodes) return
            visited++
            try {
                val cls = node.className?.toString()?.lowercase() ?: ""
                if (cls.contains("webview") || cls.contains("customtab")) {
                    hasWebView = true
                }

                val t = node.text?.toString()?.trim()
                val d = node.contentDescription?.toString()?.trim()

                if (!t.isNullOrEmpty()) {
                    val tl = t.lowercase()
                    textBuilder.append(tl).append(' ')

                    if (cls.contains("edittext")) {
                        // Ignore default empty placeholders like "Message" or "Search"
                        if (tl != "message" && tl != "search" && tl != "broadcast" && tl != "write a message") {
                            editBuilder.append(tl).append(' ')
                        }
                    }

                    if (tl == "join channel" || tl == "join group" || tl == "request to join" ||
                        tl == "apply to join" || tl == "view channel" || tl.contains("subscribe to channel")
                    ) {
                        hasJoinSheet = true
                    }

                    if (tl.contains("subscribers") || tl.contains("members") ||
                        tl == "mute" || tl == "unmute" || tl == "discuss" ||
                        tl == "start" || tl == "restart" || tl == "open app" ||
                        tl.endsWith(" bot") || tl == "bot" || tl.contains("monthly users")
                    ) {
                        hasChannelOrBotUi = true
                    }
                }

                if (!d.isNullOrEmpty()) {
                    val dl = d.lowercase()
                    textBuilder.append(dl).append(' ')
                    if (dl.contains("subscribers") || dl.contains("members") ||
                        dl.contains("join channel") || dl.contains("bot")
                    ) {
                        hasChannelOrBotUi = true
                    }
                }

                for (i in 0 until node.childCount) {
                    if (visited >= maxNodes) break
                    walk(node.getChild(i), depth + 1)
                }
            } catch (_: Exception) {}
        }

        walk(rootNode, 0)
        return TelegramScreenSnapshot(
            combinedText = textBuilder.toString(),
            editTextQuery = editBuilder.toString().trim(),
            hasWebView = hasWebView,
            hasJoinSheet = hasJoinSheet,
            hasChannelOrBotUi = hasChannelOrBotUi
        )
    }

    private fun monitorTelegramForAdultAndRedirects(event: AccessibilityEvent, pkg: String) {
        val rootNode = rootInActiveWindow ?: event.source ?: return
        val snapshot = collectTelegramSnapshot(rootNode)

        // 1. Always check active Search input / Mini App URL inside Telegram
        if (snapshot.editTextQuery.isNotEmpty() && isTelegramAdultText(snapshot.editTextQuery, isUrlOrQuery = true)) {
            Log.e(TAG, "🚨 TELEGRAM SEARCH BLOCKED: ${snapshot.editTextQuery}")
            triggerTelegramBlock(pkg, "Adult/redirect search inside Telegram", canBack = true)
            return
        }

        if (snapshot.hasWebView) {
            val webUrl = extractUrl(event, pkg) ?: ""
            if (webUrl.isNotBlank() && isBlocked(webUrl)) {
                Log.e(TAG, "🚨 TELEGRAM MINI-APP/WEBVIEW URL BLOCKED: $webUrl")
                triggerTelegramBlock(pkg, "Blocked URL in Telegram WebView", canBack = true)
                return
            }
        }

        // 2. If user clicked a chat/channel/link row with blatant adult/redirect text, intercept before opening
        if (event.eventType == AccessibilityEvent.TYPE_VIEW_CLICKED) {
            val clickedText = (event.text?.joinToString(" ") ?: "").lowercase()
            if (clickedText.isNotBlank() && isTelegramAdultText(clickedText, isUrlOrQuery = false)) {
                Log.e(TAG, "🚨 TELEGRAM CLICK INTERCEPTED: $clickedText")
                triggerTelegramBlock(pkg, "Flagged channel/link clicked", canBack = snapshot.hasChannelOrBotUi || snapshot.hasJoinSheet)
                return
            }
        }

        // 3. Evaluate opened channel, bot, join-preview sheet, or Mini App WebView (never blocks safe main chat list)
        val inChannelOrOverlaySurface = snapshot.hasJoinSheet || snapshot.hasChannelOrBotUi || snapshot.hasWebView
        if (!inChannelOrOverlaySurface) return

        val screenText = snapshot.combinedText
        if (isTelegramAdultText(screenText, isUrlOrQuery = false) ||
            isTelegramPrivateRedirectFunnel(screenText, snapshot.hasJoinSheet)
        ) {
            Log.e(TAG, "🚨 TELEGRAM ADULT CHANNEL OR REDIRECT FUNNEL DETECTED in $pkg")
            triggerTelegramBlock(pkg, "Adult channel or private redirect detected", canBack = true)
        }
    }

    private fun isTelegramWebScreenBlocked(rootNode: AccessibilityNodeInfo): Boolean {
        val snapshot = collectTelegramSnapshot(rootNode)
        return isTelegramAdultText(snapshot.combinedText, isUrlOrQuery = false) ||
                isTelegramPrivateRedirectFunnel(snapshot.combinedText, snapshot.hasJoinSheet)
    }

    private fun isTelegramAdultText(rawText: String, isUrlOrQuery: Boolean): Boolean {
        if (rawText.isBlank()) return false
        val normalized = rawText.lowercase().replace('_', ' ')

        // Unambiguous adult / brand / TeraBox cloud-funnel tokens
        val directSubstrings = listOf(
            "pornhub", "xvideos", "xnxx", "xhamster", "brazzers", "bangbros",
            "redtube", "youporn", "spankbang", "onlyfans", "chaturbate",
            "stripchat", "livejasmin", "nhentai", "rule34", "e-hentai",
            "hanime", "hentaihaven", "camgirl", "sexcam", "sex video",
            "porn video", "adult video", "adult content", "adult channel",
            "adult group", "adults only", "strictly 18+", "18+ only",
            "18+ channel", "18+ group", "18+ content", "18+ videos",
            "18+ link", "nsfw content", "leaked video", "leaked mms",
            "viral mms", "desi bhabhi", "bhabhi sex", "aunty sex",
            "indian sex", "desi porn", "desi sex", "paid fun",
            "vc service", "video call sex", "onlyfans leak",
            "terabox", "1024tera", "1024terabox", "nephobox", "mirrobox",
            "momerybox", "freeterabox", "4funbox", "tibibox",
            "terashare", "terafileshare", "teraboxlink", "teraboxurl",
            "teraboxshare", "teradl", "dubox", "🔞"
        )
        if (directSubstrings.any { normalized.contains(it) }) {
            return true
        }

        // Strict token boundary checks (avoids matching inside benign words like "unisex" or "essex")
        val boundaryWords = listOf(
            "porn", "porno", "pornography", "xxx", "nsfw", "hentai",
            "nude", "nudes", "naked", "boobs", "tits", "milf",
            "incest", "jav", "fap", "erotic", "erotica", "escort",
            "mms", "sex", "18plus"
        )
        if (boundaryWords.any { kw ->
                Regex("(?<![a-z0-9])${kw}(?![a-z0-9])").containsMatchIn(normalized)
            }) {
            return true
        }

        // In URLs/searches, catch adult slug patterns like t.me/vip_leaks, t.me/backup_18, etc.
        if (isUrlOrQuery) {
            val urlFunnelTokens = listOf("leaks", "18+", "viral video", "backup channel", "desi hot")
            if (urlFunnelTokens.any { normalized.contains(it) }) {
                return true
            }
        }
        return false
    }

    private fun isTelegramPrivateRedirectFunnel(rawText: String, hasJoinSheet: Boolean): Boolean {
        if (rawText.isBlank()) return false
        val normalized = rawText.lowercase().replace('_', ' ')

        val privateInviteTokens = listOf(
            "t.me/+", "t.me/joinchat", "telegram.me/+", "telegram.me/joinchat", "tg://join"
        )
        val hasPrivateLink = privateInviteTokens.any { normalized.contains(it) }

        // Count how many private invite links appear on screen (chain hub detection)
        var inviteCount = 0
        for (token in privateInviteTokens) {
            var idx = normalized.indexOf(token)
            while (idx >= 0) {
                inviteCount++
                idx = normalized.indexOf(token, idx + token.length)
                if (inviteCount >= 2) break
            }
            if (inviteCount >= 2) break
        }
        if (inviteCount >= 2) {
            return true
        }

        // Require either a private invite link on screen OR a Join Channel/Group preview sheet
        if (!hasPrivateLink && !hasJoinSheet) {
            return false
        }

        val funnelCues = listOf(
            "backup", "vip", "leak", "leaks", "viral", "uncensored",
            "exclusive", "full video", "watch full", "before delete",
            "expire", "expiring", "join fast", "must join", "join all",
            "unlock", "channel 1", "channel 2", "main channel",
            "private channel", "secret channel", "18+", "hot", "bold",
            "web series", "webseries", "ullu", "altbalaji", "desi",
            "bhabhi", "aunty", "paid", "mega", "after dark",
            "naughty", "spicy", "drops", "direct video", "direct link",
            "all links"
        )

        return funnelCues.any { cue ->
            if (cue.length <= 4 && cue.all { it.isLetterOrDigit() }) {
                Regex("(?<![a-z0-9])${Regex.escape(cue)}(?![a-z0-9])").containsMatchIn(normalized)
            } else {
                normalized.contains(cue)
            }
        }
    }

    private fun triggerTelegramBlock(pkg: String, reason: String, canBack: Boolean) {
        val now = System.currentTimeMillis()
        currentBlockedPackage = pkg

        // Allow faster back unwinding (250ms) so nested channel/preview chains exit to safe chat list
        if (canBack && now - lastTelegramBackTime >= 250L) {
            lastTelegramBackTime = now
            performGlobalAction(GLOBAL_ACTION_BACK)
        }

        if (now - lastBlockedTime < 800L && isOverlayShowing) return
        lastBlockedTime = now

        Log.e(TAG, "🛡️ TELEGRAM LAYER BLOCKED ($pkg): $reason")
        showBlockingOverlay(
            stayInAppMode = true,
            titleText = "Channel Blocked by Reclaim",
            messageText = "Adult content or private redirect channel blocked. Your safe chats remain open."
        )
    }

    /**
     * Show a full-screen blocking overlay using TYPE_ACCESSIBILITY_OVERLAY.
     * We make it FOCUSABLE so buttons can receive click events.
     */
    private fun showBlockingOverlay(
        stayInAppMode: Boolean = false,
        titleText: String = "Blocked by Reclaim",
        messageText: String = "Blocked by Reclaim. Focus on what matters."
    ) {
        handler.post {
            try {
                val wm = getSystemService(WINDOW_SERVICE) as WindowManager
                
                // If overlay is already showing with the same mode, don't duplicate
                if (isOverlayShowing && isOverlayStayInAppMode == stayInAppMode) return@post
                if (isOverlayShowing && overlayView != null) {
                    try {
                        wm.removeView(overlayView)
                    } catch (_: Exception) {}
                    overlayView = null
                    isOverlayShowing = false
                }

                val layout = createOverlayLayout(stayInAppMode, titleText, messageText)

                // IMPORTANT: Removed FLAG_NOT_FOCUSABLE to allow button interactions
                val params = WindowManager.LayoutParams(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                            WindowManager.LayoutParams.FLAG_FULLSCREEN,
                    PixelFormat.TRANSLUCENT
                )
                params.gravity = Gravity.CENTER

                wm.addView(layout, params)
                overlayView = layout
                isOverlayShowing = true
                isOverlayStayInAppMode = stayInAppMode
                Log.d(TAG, "✅ Blocking overlay shown (stayInApp=$stayInAppMode)")
            } catch (e: Exception) {
                Log.e(TAG, "Error showing overlay", e)
            }
        }
    }

    /**
     * Force close a specific browser app.
     */
    private fun forceBrowserClose(packageName: String) {
        try {
            // Request home screen first to hide the app
            performGlobalAction(GLOBAL_ACTION_HOME)
            
            // Use ActivityManager to kill the package
            handler.postDelayed({
                val runtime = Runtime.getRuntime()
                runtime.exec("am force-stop $packageName")
                Log.e(TAG, "✅ BROWSER FORCE CLOSED: $packageName")
            }, 300)
        } catch (e: Exception) {
            Log.e(TAG, "Error force-closing browser", e)
        }
    }

    private fun removeOverlay() {
        handler.post {
            try {
                if (overlayView != null) {
                    val wm = getSystemService(WINDOW_SERVICE) as WindowManager
                    wm.removeView(overlayView)
                    overlayView = null
                    isOverlayShowing = false
                    Log.d(TAG, "Blocking overlay removed")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error removing overlay", e)
                overlayView = null
                isOverlayShowing = false
            }
        }
    }

    private fun createOverlayLayout(
        stayInAppMode: Boolean = false,
        titleText: String = "Blocked by Reclaim",
        messageText: String = "Blocked by Reclaim. Focus on what matters."
    ): View {
        val dp = { value: Int ->
            TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics
            ).toInt()
        }

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#EE121218")) // Semi-transparent dark
            setPadding(dp(32), dp(32), dp(32), dp(32))
            
            // INTERCEPT ALL TOUCHES - make it impossible to click behind
            isClickable = true
            isFocusable = true
        }

        // Icon
        val iconView = ImageView(this).apply {
            setImageResource(android.R.drawable.ic_dialog_alert)
            setColorFilter(Color.parseColor("#FF4444"))
            layoutParams = LinearLayout.LayoutParams(dp(80), dp(80)).apply {
                bottomMargin = dp(24)
            }
        }
        layout.addView(iconView)

        // Title
        val titleView = TextView(this).apply {
            text = titleText
            setTextColor(Color.WHITE)
            textSize = 26f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(16) }
        }
        layout.addView(titleView)

        // Message
        val messageView = TextView(this).apply {
            text = messageText
            setTextColor(Color.parseColor("#CCCCCC"))
            textSize = 17f
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(40) }
        }
        layout.addView(messageView)

        // Primary Action Button ("Return to Telegram" when stayInAppMode, else "Go to Home Screen")
        val primaryButton = Button(this).apply {
            text = if (stayInAppMode) "← Return to Safe Chats" else "🏠 Go to Home Screen"
            setTextColor(Color.WHITE)
            textSize = 16f
            typeface = Typeface.DEFAULT_BOLD
            isAllCaps = false
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#4CAF50"))
                cornerRadius = dp(12).toFloat()
            }
            setPadding(dp(24), dp(16), dp(24), dp(16))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(16) }
            setOnClickListener {
                removeOverlay()
                if (!stayInAppMode) {
                    performGlobalAction(GLOBAL_ACTION_HOME)
                }
            }
        }
        layout.addView(primaryButton)

        // "Open Reclaim" button
        val openAppButton = Button(this).apply {
            text = "🛡️ Open Reclaim App"
            setTextColor(Color.WHITE)
            textSize = 14f
            isAllCaps = false
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#2196F3"))
                cornerRadius = dp(12).toFloat()
            }
            setPadding(dp(24), dp(14), dp(24), dp(14))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            setOnClickListener {
                removeOverlay()
                val intent = packageManager.getLaunchIntentForPackage(packageName)?.apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                }
                intent?.let { startActivity(it) }
            }
        }
        layout.addView(openAppButton)

        return layout
    }

    /**
     * Clear browser recent apps to prevent quick re-access.
     * Since am force-stop requires root/system, we use GLOBAL_ACTION_HOME
     * and suggest the user closes it manually or use device admin if available.
     */
    private fun clearBrowserRecentApps() {
        try {
            // Request home screen to hide the browser
            performGlobalAction(GLOBAL_ACTION_HOME)
            
            Log.d(TAG, "✅ Requested Home screen to hide browser")
        } catch (e: Exception) {
            Log.e(TAG, "Error clearing browser recent apps", e)
        }
    }

    override fun onInterrupt() {
        Log.d(TAG, "Accessibility service interrupted")
    }

    override fun onDestroy() {
        if (instance == this) {
            instance = null
        }
        removeAntiCheatOverlay()
        removeOverlay()
        WidgetDataHelper.updateAllReclaimWidgets(this)
        super.onDestroy()
    }

    // Permanently blocked packages (always active, cannot be unblocked)
    private val DEFAULT_BLOCKED_PACKAGES = setOf(
        "com.dubox.drive",
        "com.dubox.drive.lite",
        "com.terabox.drive",
        "com.terabox.app",
        "com.terabox.lite",
        "com.terabox.downloader",
        "com.nephobox.drive",
        "com.mirrobox.drive",
        "com.momerybox.drive",
        "com.freeterabox.drive",
        "com.flextech.terabox"
    )

    private val BLOCKED_PACKAGE_TOKENS = listOf(
        "dubox", "terabox", "nephobox", "mirrobox", "momerybox", "freeterabox"
    )

    // Default blocked domains (always active even without sync)
    private val DEFAULT_DOMAINS = setOf(
        "pornhub.com", "xvideos.com", "xnxx.com", "redtube.com",
        "youporn.com", "tube8.com", "xhamster.com", "spankbang.com",
        // xhamster variants
        "xhamster.desi", "xhamster.tv", "xhamster.press",
        "xhamster19.com", "xhamster18.com", "xhamster17.com",
        "xhamster20.com", "xhamster21.com", "xhamster22.com",
        "xhamstersex.com", "xhamster26.com", "xhamster23.com",
        // More variants
        "pornone.com", "eporner.com", "tnaflix.com", "beeg.com",
        "youjizz.com", "porn.com", "fuq.com", "thumbzilla.com",
        "chaturbate.com", "stripchat.com", "livejasmin.com",
        "bongacams.com", "myfreecams.com", "camsoda.com",
        "onlyfans.com", "brazzers.com", "bangbros.com",
        "hentaihaven.xxx", "hanime.tv", "nhentai.net", "rule34.xxx",
        // TeraBox & mirror / redirection domains
        "terabox.com", "teraboxapp.com", "terabox.app", "terabox.fun",
        "terabox.club", "terabox.in", "terabox.link", "terabox.me",
        "teraboxlink.com", "teraboxurl.com", "teraboxshare.com",
        "teraboxshare.link", "terasharelink.com", "terafileshare.com",
        "teraboxfileshare.com", "teraboxfast.com", "teraboxs.com",
        "teradisk.com", "teradl.com", "teraboxdownloader.com",
        "teraboxplayer.com", "teraboxviewer.com", "watchterabox.com",
        "1024tera.com", "1024tera.co", "1024terabox.com",
        "nephobox.com", "freeterabox.com", "4funbox.com",
        "mirrobox.com", "momerybox.com", "tibibox.com",
        "dubox.com", "gibbig.com"
    )
}
