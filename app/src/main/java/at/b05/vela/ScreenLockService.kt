package at.b05.vela

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent

/**
 * Handy: schaltet bei Doppeltipp auf den Startbildschirm den Bildschirm aus (wie beim Pixel-Launcher).
 * Android erlaubt das Sperren ohne Geräteadministrator nur einer Bedienungshilfe – sie liest nichts mit.
 * Entsperren per Fingerabdruck/Gesicht bleibt möglich (anders als bei „Geräteadministrator“).
 */
class ScreenLockService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    companion object {
        @Volatile
        var instance: ScreenLockService? = null

        /** Bildschirm aus. false = Bedienungshilfe ist nicht eingeschaltet. */
        fun lockScreen(): Boolean = instance?.performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN) ?: false

        fun isEnabled(ctx: Context): Boolean {
            val me = ComponentName(ctx, ScreenLockService::class.java)
            val list = Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
            return list.split(':').any { ComponentName.unflattenFromString(it) == me }
        }
    }
}
