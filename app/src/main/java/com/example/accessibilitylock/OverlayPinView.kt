package com.example.accessibilitylock

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.util.AttributeSet
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.TextView
import androidx.core.content.ContextCompat

/**
 * Full-screen overlay view for PIN lock input.
 */
class OverlayPinView : FrameLayout {

    private var pinValidatedListener: ((String) -> Unit)? = null
    private var cancelListener: (() -> Unit)? = null

    private lateinit var titleText: TextView
    private lateinit var pinDisplay: TextView
    private lateinit var errorText: TextView
    private val digitButtons = arrayListOf<Button>()
    private lateinit var backButton: Button
    private lateinit var clearButton: Button

    private val enteredDigits = mutableListOf<String>()
    private val maxPinLength = 4

    constructor(context: Context) : super(context) {
        init(context)
    }

    constructor(context: Context, attrs: AttributeSet?) : super(context, attrs) {
        init(context)
    }

    constructor(context: Context, attrs: AttributeSet?, defStyleAttr: Int) :
        super(context, attrs, defStyleAttr) {
        init(context)
    }

    private fun init(context: Context) {
        val inflater = LayoutInflater.from(context)
        val view = inflater.inflate(R.layout.activity_pin_lock, this, true)

        titleText = view.findViewById(R.id.title_text)
        pinDisplay = view.findViewById(R.id.pin_display)
        errorText = view.findViewById(R.id.error_text)
        backButton = view.findViewById(R.id.back_button)
        clearButton = view.findViewById(R.id.clear_button)

        // Initialize digit buttons
        val buttonIds = listOf(
            R.id.digit_1, R.id.digit_2, R.id.digit_3,
            R.id.digit_4, R.id.digit_5, R.id.digit_6,
            R.id.digit_7, R.id.digit_8, R.id.digit_9,
            R.id.digit_0
        )

        buttonIds.forEach { id ->
            val button = findViewById<Button>(id)
            digitButtons.add(button)
            button.setOnClickListener { onDigitClicked(button.text.toString()) }
        }

        backButton.setOnClickListener {
            removeLastDigit()
        }

        clearButton.setOnClickListener {
            clearPin()
        }

        // Set background and properties
        setBackgroundColor(ContextCompat.getColor(context, R.color.overlay_bg))

        titleText.text = context.getString(R.string.enter_pin)
    }

    fun setPinValidatedListener(listener: (String) -> Unit) {
        pinValidatedListener = listener
    }

    fun setCancelListener(listener: () -> Unit) {
        cancelListener = listener
    }

    fun showError() {
        errorText.text = "Incorrect PIN"
        errorText.visibility = View.VISIBLE

        // Animate error shake
        animateErrorShake()

        // Clear error after delay
        postDelayed({
            errorText.visibility = View.GONE
        }, 1500)
    }

    private fun animateErrorShake() {
        val animator = ValueAnimator.ofFloat(0f, -20f, 20f, -20f, 20f, 0f)
        animator.addUpdateListener { animation ->
            val value = animation.animatedValue as Float
            translationX = value
        }
        animator.duration = 300
        animator.start()
    }

    private fun onDigitClicked(digit: String) {
        if (enteredDigits.size >= maxPinLength) return

        enteredDigits.add(digit)
        updatePinDisplay()

        if (enteredDigits.size == maxPinLength) {
            validatePin()
        }
    }

    private fun removeLastDigit() {
        if (enteredDigits.isEmpty()) return

        enteredDigits.removeAt(enteredDigits.size - 1)
        updatePinDisplay()
    }

    private fun clearPin() {
        enteredDigits.clear()
        updatePinDisplay()
    }

    private fun updatePinDisplay() {
        val displayText = enteredDigits.joinToString(separator = " • ") { "•" }
        pinDisplay.text = displayText
        errorText.visibility = View.GONE
    }

    private fun validatePin() {
        val pin = enteredDigits.joinToString()
        pinValidatedListener?.invoke(pin)
    }
}