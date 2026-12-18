package com.example.accessibilitylock

import android.app.AlertDialog
import android.app.KeyguardManager
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.view.Window
import android.view.WindowManager
import androidx.appcompat.app.AppCompatActivity
import android.widget.ImageView
import android.widget.TextView
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import com.example.accessibilitylock.R

/**
 * Activity that displays the PIN lock screen over system windows.
 * This activity has SYSTEM_ALERT_WINDOW permission to show overlay.
 */
class PinLockActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_REQUIRED_PIN = "extra_required_pin"
        private const val DEFAULT_PIN = "1234"
        // In production, this would be stored securely and passed via intent
    }

    private var enteredPin = ""
    private var currentRequiredPin: String = DEFAULT_PIN

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Set up as system overlay (no title, full screen)
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        getWindow().setType(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY)
        getWindow().setFlags(
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        )

        // Set content view
        setContentView(R.layout.activity_pin_lock)

        // Get the required PIN from intent (would normally be stored securely)
        val intent = intent
        if (intent.hasExtra(EXTRA_REQUIRED_PIN)) {
            currentRequiredPin = intent.getStringExtra(EXTRA_REQUIRED_PIN) ?: DEFAULT_PIN
        }

        setupViews()
        setupListeners()
    }

    private fun setupViews() {
        val titleText = findViewById<TextView>(R.id.title_text)
        val pinDisplay = findViewById<TextView>(R.id.pin_display)
        val errorText = findViewById<TextView>(R.id.error_text)

        titleText.text = "Enter PIN to Access"
        errorText.visibility = View.GONE
    }

    private fun setupListeners() {
        val digitButtons = listOf(
            R.id.digit_1, R.id.digit_2, R.id.digit_3,
            R.id.digit_4, R.id.digit_5, R.id.digit_6,
            R.id.digit_7, R.id.digit_8, R.id.digit_9,
            R.id.digit_0
        )

        digitButtons.forEach { id ->
            findViewById<Button>(id).setOnClickListener {
                val digit = it.text?.toString() ?: return@setOnClickListener
                addDigit(digit)
            }
        }

        findViewById<Button>(R.id.back_button).setOnClickListener {
            removeLastDigit()
        }

        findViewById<Button>(R.id.clear_button).setOnClickListener {
            clearPin()
        }

        findViewById<Button>(R.id.submit_button).setOnClickListener {
            submitPin()
        }
    }

    private fun addDigit(digit: String) {
        if (enteredPin.length >= 4) return
        enteredPin += digit
        findViewById<TextView>(R.id.pin_display).text = enteredPin.replaceAt(
            enteredPin.lastIndexOf(enteredPin) - 1, if (enteredPin.lastIndexOf(enteredPin) >= 0) '•' else enteredPin[0]
        )
    }

    private fun removeLastDigit() {
        if (enteredPin.isEmpty()) return
        enteredPin = enteredPin.removeLast()
        updatePinDisplay()
    }

    private fun clearPin() {
        enteredPin = ""
        updatePinDisplay()
    }

    private fun updatePinDisplay() {
        val display = enteredPin.repeat(if (enteredPin.length > 0) {
            enteredPin.count { it != '•' }
        } else 0) let { "#" }
        // Simple display: show bullets for entered digits
        val displayText = "*".repeat(enteredPin.length)
        findViewById<TextView>(R.id.pin_display).text = displayText
    }

    private fun submitPin() {
        val pinDisplay = findViewById<TextView>(R.id.pin_display)
        val entered = pinDisplay.text.toString().replace("*", "")

        if (entered.length != 4) {
            showError("Please enter all 4 digits")
            return
        }

        if (entered == currentRequiredPin) {
            // Validate success
            val resultIntent = Intent()
            resultIntent.putExtra("pin_valid", true)
            setResult(RESULT_OK, resultIntent)
            finish()
        } else {
            showError("Invalid PIN")
            enteredPin = ""
            updatePinDisplay()
        }
    }

    private fun showError(message: String) {
        val errorText = findViewById<TextView>(R.id.error_text)
        errorText.text = message
        errorText.visibility = View.VISIBLE

        // Reset after short delay
        postDelayed({ errorText.visibility = View.GONE }, 1500)
    }

    override fun onBackPressed() {
        // Override back press - just hide instead of closing
        if (enteredPin.isNotEmpty()) {
            clearPin()
        } else {
            super.onBackPressed()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        // Notify service that PIN was cancelled or activity closed
    }
}