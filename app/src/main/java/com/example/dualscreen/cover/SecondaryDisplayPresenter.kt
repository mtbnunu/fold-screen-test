package com.example.dualscreen.cover

import android.app.Activity
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Display
import android.view.WindowManager
import androidx.core.content.ContextCompat
import com.example.dualscreen.book.CoverState
import com.example.dualscreen.cover.CoverScreenPresenter.Status

/**
 * Backend #2: enumerate physical/logical displays with [DisplayManager] and put a
 * [CoverPresentation] on the first one that is not the display hosting [activity].
 *
 * Works wherever the cover panel is exposed as its own logical display (some OEM builds,
 * Android emulator "secondary display" simulation, external HDMI/cast displays). On most
 * stock foldable builds both panels share one logical display, so this finds nothing and
 * [RearDisplayPresenter] is the path that actually reaches the cover screen.
 */
class SecondaryDisplayPresenter(
    private val activity: Activity,
    private val onStatus: (Status) -> Unit,
    /** Called whenever the set of displays changes, so a coordinator can re-pick a backend. */
    private val onDisplaysChanged: () -> Unit = {},
) : CoverScreenPresenter {

    private val displayManager = activity.getSystemService(DisplayManager::class.java)
    private val mainHandler = Handler(Looper.getMainLooper())

    private var presentation: CoverPresentation? = null
    private var wanted: CoverState? = null
    private var listening = false

    /** When unfolded, OEMs may report the cover as STATE_OFF; we still try to drive it. */
    var allowPoweredOffDisplays: Boolean = false

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = changed()
        override fun onDisplayRemoved(displayId: Int) = changed()
        override fun onDisplayChanged(displayId: Int) = changed()

        private fun changed() {
            reconcile()
            onDisplaysChanged()
        }
    }

    /** True if a candidate display exists right now. */
    fun hasCandidate(): Boolean = findCoverDisplay() != null

    fun startListening() {
        if (listening) return
        listening = true
        displayManager.registerDisplayListener(displayListener, mainHandler)
    }

    fun stopListening() {
        if (!listening) return
        listening = false
        displayManager.unregisterDisplayListener(displayListener)
    }

    override fun start(state: CoverState) {
        wanted = state
        reconcile()
    }

    override fun update(state: CoverState) {
        wanted = state
        presentation?.bind(state)
    }

    override fun stop() {
        wanted = null
        dismiss()
        onStatus(Status.Idle)
    }

    private fun reconcile() {
        val state = wanted ?: return
        val target = findCoverDisplay()
        val current = presentation

        if (current != null && target != null && current.display.displayId == target.displayId) {
            current.bind(state)
            return
        }
        dismiss()
        if (target == null) {
            onStatus(Status.Unavailable("no secondary display found"))
            return
        }
        if (activity.isFinishing || activity.isDestroyed) return

        onStatus(Status.Starting)
        val p = CoverPresentation(activity, target)
        p.setOnDismissListener {
            if (presentation === p) presentation = null
        }
        try {
            p.bind(state)
            p.show()
            presentation = p
            onStatus(Status.Showing(BACKEND, target.displayId))
        } catch (e: WindowManager.InvalidDisplayException) {
            Log.w(TAG, "Display ${target.displayId} went away before show()", e)
            onStatus(Status.Unavailable("display ${target.displayId} became invalid"))
        }
    }

    private fun dismiss() {
        presentation?.let {
            presentation = null
            it.dismiss()
        }
    }

    private fun findCoverDisplay(): Display? {
        val hostId = ContextCompat.getDisplayOrDefault(activity).displayId
        fun usable(d: Display) =
            d.displayId != hostId && d.isValid &&
                (allowPoweredOffDisplays || d.state != Display.STATE_OFF)

        // Prefer displays the system itself flags as suitable for presentations.
        displayManager.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION)
            .firstOrNull(::usable)?.let { return it }
        return displayManager.displays.firstOrNull(::usable)
    }

    companion object {
        const val BACKEND = "presentation"
        private const val TAG = "SecondaryDisplay"
    }
}
