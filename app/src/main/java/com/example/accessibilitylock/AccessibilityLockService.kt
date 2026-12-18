package com.example.accessibilitylock

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.InterruptCallback
import android.app.KeyguardManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast
import androidx.core.app.ActivityCompat

/**
 * Accessibility Service that monitors window state changes.
 * When device is locked and power dialog opens, shows PIN lock overlay.
 */
class AccessibilityLockService : AccessibilityService() {

    companion object {
        const val PIN_LOCK_REQUEST_ACTION = "com.example.accessibilitylock.action.SHOW_PIN_LOCK"
        const val PIN_VALID_ACTION = "com.example.accessibilitylock.action.PIN_VALID"
        const val PIN_INVALID_ACTION = "com.example.accessibilitylock.action.PIN_INVALID"
        const val EXTRA_PIN = "extra_pin"
        private const val VALID_PIN = "1234" // In production, use secure storage
        private const val POWER_DIALOG_PACKAGES = listOf("android", "com.android.systemui")
    }

    private lateinit var windowManager: WindowManager
    private var overlayView: OverlayPinView? = null
    private var isOverlayActive = false
    private val mainHandler = Handler(Looper.getMainLooper())

    override fun onServiceConnected() {
        super.onServiceConnected()
        android.util.Log.i("AccessibilityLockService", "Service connected")
    }

    override fun onInterrupt() {
        // Required override
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        event?.let { handleAccessibilityEvent(it) }
    }

    private fun handleAccessibilityEvent(event: AccessibilityEvent) {
        // Only monitor window state changes
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return

        val packageName = event.packageName?.toString() ?: return
        val className = event.className?.toString() ?: return

        // Check if this is a power dialog
        if (isPowerDialogOpen(packageName, className)) {
            handlePowerDialogOpen()
        }
    }

    private fun isPowerDialogOpen(packageName: String, className: String): Boolean {
        // Check for system UI package
        if (packageName == "android" || packageName == "com.android.systemui") {
            // Check for power menu related classes
            val powerMenuClasses = listOf(
                "com.android.systemui.power.PowerMenu",
                "com.android.systemui.power.PowerMenuController",
                "com.android.systemui.util.RingDurationSpecView",
                "com.android.internal.policy.impl.PhoneWindowPunchOutListener"
            )

            // Check for power menu class or content
            if (powerMenuClasses.any { className.startsWith(it) }) {
                return true
            }

            // Also check for generic power dialog indicators
            if (className.contains("Power", ignoreCase = true) ||
                className.contains("Dialog", ignoreCase = true)) {
                return true
            }
        }

        // Additional detection: check if we're in keyguard (locked) and recent apps/power menu
        if (packageName == "com.android.systemui" || packageName == "android") {
            return true
        }

        return false
    }

    private fun handlePowerDialogOpen() {
        // First check if device is locked
        if (!isDeviceLocked()) {
            android.util.Log.d("AccessibilityLockService", "Device not locked, ignoring power dialog")
            return
        }

        // Perform global back action
        performGlobalAction(GLOBAL_ACTION_BACK)

        // Show overlay with PIN lock
        showPinOverlay()
    }

    private fun isDeviceLocked(): Boolean {
        val keyguardManager = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            keyguardManager.isKeyguardLocked
        } else {
            @Suppress("DEPRECATION")
            keyguardManager.isKeyguardShielded
        }
    }

    private fun showPinOverlay() {
        // Check for SYSTEM_ALERT_WINDOW permission
        if (!Settings.canDrawOverlays(this)) {
            // Request permission
            val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION).apply {
                data = android.net.Uri.parse("package:$packageName")
            }
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(intent)
            return
        }

        if (isOverlayActive) return

        try {
            windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager

            overlayView = OverlayPinView(this).apply {
                setPinValidatedListener { pin ->
                    validatePin(pin)
                }

                setCancelListener {
                    hidePinOverlay()
                }
            }

            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                } else {
                    @Suppress("DEPRECATION")
                    WindowManager.LayoutParams.TYPE_PHONE
                },
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        or WindowManager.LayoutParams.FLAG_LAYOUT_NO_TILT
                        or WindowManager.LayoutParams.SYSTEM_EQUIVALENT_DISMISS_OVERLAY,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.CENTER
                screenWidth = windowManager.defaultDisplay.width
                screenHeight = windowManager.defaultDisplay.height
            }

            windowManager.addView(overlayView, params)
            isOverlayActive = true

            // Log for debugging
            android.util.Log.i("AccessibilityLockService", "PIN overlay shown")

        } catch (e: Exception) {
            android.util.Log.e("AccessibilityLockService", "Error showing overlay: ${e.message}")
            Toast.makeText(this, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun hidePinOverlay() {
        if (!isOverlayActive || overlayView == null || windowManager == null) return

        try {
            windowManager.removeView(overlayView)
            isOverlayActive = false
            overlayView = null
            android.util.Log.i("AccessibilityLockService", "PIN overlay hidden")
        } catch (e: Exception) {
            android.util.Log.e("AccessibilityLockService", "Error hiding overlay: ${e.message}")
        }
    }

    private fun validatePin(pin: String) {
        if (pin == VALID_PIN) {
            android.util.Log.i("AccessibilityLockService", "PIN validated successfully")
            hidePinOverlay()
            // Allow user to proceed
            Toast.makeText(this, "Access granted", Toast.LENGTH_SHORT).show()
        } else {
            android.util.Log.w("AccessibilityLockService", "Invalid PIN entered")
            // Show error in overlay
            overlayView?.showError()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isOverlayActive) {
            hidePinOverlay()
        }
    }
}