package com.example.dualscreen.cover

import android.app.Presentation
import android.content.Context
import android.os.Bundle
import android.view.Display
import android.view.WindowManager
import com.example.dualscreen.book.CoverState

/**
 * A [Presentation] is a Dialog whose window lives on a *different* [Display]. Its own
 * [getContext] is configured for that display, so all inflation happens through it.
 */
class CoverPresentation(
    outerContext: Context,
    display: Display,
) : Presentation(outerContext, display) {

    private var content: CoverContent? = null
    private var pending: CoverState? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window?.addFlags(
            // Keep *this* display awake for as long as the presentation is shown. This is
            // the supported, per-window replacement for SCREEN_BRIGHT_WAKE_LOCK.
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                // The cover is display-only while the device is open in the user's hands:
                // ignore palm touches on the back of the device.
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
        )
        val c = CoverContent(context)
        content = c
        setContentView(c.view)
        pending?.let(c::bind)
    }

    fun bind(state: CoverState) {
        pending = state
        content?.bind(state)
    }
}
