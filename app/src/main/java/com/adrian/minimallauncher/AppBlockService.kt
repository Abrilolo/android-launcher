package com.adrian.minimallauncher

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import com.adrian.minimallauncher.data.AppUsage
import com.adrian.minimallauncher.data.BlockConfig
import com.adrian.minimallauncher.data.BlockState
import com.adrian.minimallauncher.data.BlockType
import com.adrian.minimallauncher.data.SettingsRepository
import com.adrian.minimallauncher.data.TrustedClock
import com.adrian.minimallauncher.data.UsageRepository
import com.adrian.minimallauncher.data.epochMs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Makes the blocks hold in the whole phone: notifications, recents and links included. It is told which app comes to
 * the front or shares the screen (split view, floating video), counts the time of the limited ones and covers the blocked ones with
 * [BlockedActivity]. The user turns it on once in the phone's accessibility settings.
 */
class AppBlockService : AccessibilityService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var store: UsageRepository
    /** Null until the rules and the time already used are loaded. */
    private var config: BlockConfig? = null
    private val usage = mutableMapOf<String, AppUsage>()
    private var front: String? = null
    private var watch: Job? = null
    private var watchedFront: String? = null
    private var unsavedMs = 0L
    private var passUntil = 0L
    private var guard: Job? = null
    private val isApp = mutableMapOf<String, Boolean>()
    private var homes: Set<String> = emptySet()

    override fun onServiceConnected() {
        store = UsageRepository(this)
        homes = packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)
            .map { it.activityInfo.packageName }.toSet()
        scope.launch { SettingsRepository(this@AppBlockService).passUntil.collect { passUntil = it } }
        scope.launch {
            usage.putAll(store.usage.first())
            SettingsRepository(this@AppBlockService).blockConfig.collect {
                config = it
                restartWatch()
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val pkg = event.packageName?.toString() ?: return
            // Keyboards, the notification shade and floating panels come over an app without replacing it.
            if (pkg in homes || isApp.getOrPut(pkg) { packageManager.getLaunchIntentForPackage(pkg) != null }) front = pkg
        }
        if (event.packageName?.toString() in SETTINGS_APPS && guard?.isActive != true) guardOwnPage()
        if (watch?.isActive != true) restartWatch()
        // A blocked app that just came to the front does not wait for the next check.
        else if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && front != watchedFront) restartWatch()
    }

    /** Apps with a strict rule that can be seen now: the one in front, and the ones in split view or a floating window. */
    private fun visible(rules: BlockConfig): Set<String> {
        val shown = runCatching {
            windows.filter { it.type == AccessibilityWindowInfo.TYPE_APPLICATION }.mapNotNull { it.root?.packageName?.toString() }
        }.getOrDefault(emptyList())
        return (shown + listOfNotNull(front)).filter { it in rules.strict }.toSet()
    }

    /** Checks the visible apps right away and then every second, which is also what counts their time. */
    private fun restartWatch() {
        watch?.cancel()
        watchedFront = front
        val rules = config ?: return
        if (visible(rules).isEmpty()) return
        watch = scope.launch {
            var last = SystemClock.elapsedRealtime()
            var attempts = 0
            var seenBefore = emptySet<String>()
            try {
                while (true) {
                    val seen = visible(rules)
                    if (seen.isEmpty()) break
                    val at = SystemClock.elapsedRealtime()
                    // A long gap means the phone was asleep, not that the app was being used.
                    val passed = (at - last).coerceAtMost(2 * TICK_MS)
                    last = at
                    if (inUse()) {
                        val now = TrustedClock.now()
                        // Beside another app it must be seen twice: an app that is closing is still visible for a moment.
                        val active = seen.filter { it == front || it in seenBefore }
                        val blocked = active.firstNotNullOfOrNull { pkg ->
                            rules.stateOf(pkg, rules.rules.getValue(pkg), usage[pkg], now).takeIf { it.blocks }?.let { pkg to it }
                        }
                        active.filter { rules.rules[it] == BlockType.LIMIT && it != blocked?.first }.forEach { pkg ->
                            usage[pkg] = (usage[pkg] ?: AppUsage()).plus(passed, now.epochMs(), now.toLocalDate().toEpochDay(), rules.limit)
                            unsavedMs += passed
                        }
                        if (blocked != null) {
                            // Normally the message covers the app at once; if it is still in front, leave it by going home.
                            if (attempts++ % 3 == 2) performGlobalAction(GLOBAL_ACTION_HOME)
                            BlockedActivity.show(this@AppBlockService, blocked.first, blocked.second)
                        } else attempts = 0
                        if (unsavedMs >= SAVE_EVERY_MS) save()
                    }
                    seenBefore = seen
                    delay(TICK_MS)
                }
            } finally {
                if (unsavedMs > 0) scope.launch { save() }
            }
        }
    }

    /**
     * While the phone's settings are open, leaves the one page that turns this service off. Every other page stays
     * usable, nothing happens when no app is blocked or limited, and a change spent in the launcher opens it for a while.
     */
    private fun guardOwnPage() {
        guard = scope.launch {
            // Whole description: the list of services shows only the name, so it is not mistaken for the page.
            val mark = getString(R.string.app_block_description).substringBefore('.')
            var misses = 0
            while (misses < 4) {
                val root = rootInActiveWindow
                if (root?.packageName?.toString() !in SETTINGS_APPS) misses++ else {
                    misses = 0
                    if (guarded() && root.shows(mark)) {
                        // Out of the page first, so opening the settings again does not land on it. Back may only close a dialog.
                        var backs = 0
                        while (backs++ < 3 && rootInActiveWindow.shows(mark)) {
                            performGlobalAction(GLOBAL_ACTION_BACK)
                            delay(400)
                        }
                        BlockedActivity.show(this@AppBlockService, packageName, BlockState.Guarded)
                    }
                }
                delay(GUARD_TICK_MS)
            }
        }
    }

    private fun guarded() = config?.strict?.isNotEmpty() == true && TrustedClock.millis() >= passUntil

    private fun AccessibilityNodeInfo?.shows(text: String) =
        this != null && packageName?.toString() in SETTINGS_APPS && findAccessibilityNodeInfosByText(text).isNotEmpty()

    private suspend fun save() {
        unsavedMs = 0
        store.save(usage.toMap())
    }

    /** Screen on and unlocked: only then is the app really being used. */
    private fun inUse(): Boolean =
        getSystemService(PowerManager::class.java).isInteractive && !getSystemService(KeyguardManager::class.java).isKeyguardLocked

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val TICK_MS = 1_000L
        private const val GUARD_TICK_MS = 300L
        /** Where a service is turned off; One UI has its accessibility pages in an app of their own. */
        private val SETTINGS_APPS = setOf("com.android.settings", "com.samsung.accessibility")
        private const val SAVE_EVERY_MS = 5_000L

        fun isEnabled(context: Context): Boolean {
            val enabled = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
            val me = ComponentName(context, AppBlockService::class.java)
            return enabled.split(':').any { ComponentName.unflattenFromString(it) == me }
        }
    }
}
