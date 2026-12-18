package com.example.accessibilitylock

import android.accessibilityservice.AccessibilityService
import android.app.Activity
import android.app.KeyguardManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import android.widget.Button
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import android.widget.CompoundButton
import com.google.android.material.switchmaterial.MaterialSwitch

class MainActivity : AppCompatActivity() {

    private lateinit var accessibilityService: AccessibilityLockService
    private lateinit var keyguardManager: KeyguardManager
    private var isServiceRunning = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        keyguardManager = getSystemService(KEYGUARD_SERVICE) as KeyguardManager
        accessibilityService = AccessibilityLockService(this)

        setupViews()
        checkOverlayPermission()
    }

    private fun setupViews() {
        val serviceSwitch = findViewById<MaterialSwitch>(R.id.service_switch)
        val statusText = findViewById<TextView>(R.id.status_text)
        val testButton = findViewById<Button>(R.id.test_button)

        serviceSwitch.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked) {
                startAccessibilityService()
                statusText.text = "Service running"
                Toast.makeText(this, "Accessibility service started", Toast.LENGTH_SHORT).show()
            } else {
                stopAccessibilityService()
                statusText.text = "Service stopped"
                Toast.makeText(this, "Accessibility service stopped", Toast.LENGTH_SHORT).show()
            }
        }

        testButton.setOnClickListener {
            testPowerDialogDetection()
        }
    }

    private fun startAccessibilityService() {
        if (isServiceRunning) return

        // Check SYSTEM_ALERT_WINDOW permission
        if (!Settings.canDrawOverlays(this)) {
            requestOverlayPermission()
            return
        }

        val serviceIntent = Intent(this, AccessibilityLockService::class.java)
        serviceIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startService(serviceIntent)
        isServiceRunning = true
    }

    private fun stopAccessibilityService() {
        if (!isServiceRunning) return

        val serviceIntent = Intent(this, AccessibilityLockService::class.java)
        stopService(serviceIntent)
        isServiceRunning = false
    }

    private fun requestOverlayPermission() {
        val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION).apply {
            data = android.net.Uri.parse("package:${packageName}")
        }
        startActivityForResult(intent, 1001)
    }

    private fun checkOverlayPermissionResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (requestCode == 1001 && resultCode == Activity.RESULT_OK) {
            startAccessibilityService()
        } else {
            val statusText = findViewById<TextView>(R.id.status_text)
            statusText.text = "Overlay permission required"
            val serviceSwitch = findViewById<MaterialSwitch>(R.id.service_switch)
            serviceSwitch.isChecked = false
        }
    }

    private fun testPowerDialogDetection() {
        // Simulate power dialog detection
        if (!isDeviceLocked()) {
            Toast.makeText(this, "Device is not locked", Toast.LENGTH_SHORT).show()
            return
        }

        // If we got here, device is locked - show PIN overlay via the service
        AccessibilityLockService(this).showPinOverlay()
    }

    private fun isDeviceLocked(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            keyguardManager.isKeyguardLocked
        } else {
            keyguardManager.isKeyguardShielded
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        checkOverlayPermissionResult(requestCode, resultCode, data)
    }
}