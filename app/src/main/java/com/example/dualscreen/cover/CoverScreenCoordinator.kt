package com.example.dualscreen.cover

import androidx.appcompat.app.AppCompatActivity
import com.example.dualscreen.book.CoverState
import com.example.dualscreen.cover.CoverScreenPresenter.Status
import com.example.dualscreen.posture.Posture

/**
 * Decides *whether* and *how* to drive the cover display:
 *
 * - whether: the user enabled it, and the device is open (or posture is unknown and a
 *   separate display exists anyway).
 * - how: prefer [RearDisplayPresenter] (WindowArea, reaches the physical cover panel on
 *   supporting foldables), fall back to [SecondaryDisplayPresenter] (DisplayManager +
 *   Presentation on any other logical display).
 */
class CoverScreenCoordinator(
    activity: AppCompatActivity,
    private val onStatus: (Status) -> Unit,
) {
    private val rear = RearDisplayPresenter(activity, onStatus) { reconcile() }
    private val secondary = SecondaryDisplayPresenter(activity, onStatus) { reconcile() }

    private var active: CoverScreenPresenter? = null
    private var started = false

    var posture: Posture = Posture.NoHinge
        set(value) {
            field = value
            secondary.allowPoweredOffDisplays = value is Posture.Unfolded
            reconcile()
        }

    var enabled: Boolean = true
        set(value) {
            field = value
            reconcile()
        }

    var state: CoverState? = null
        set(value) {
            field = value
            if (value != null) active?.update(value)
            if (active == null) reconcile()
        }

    init {
        rear.observe()
    }

    fun onStart() {
        started = true
        secondary.startListening()
        reconcile()
    }

    fun onStop() {
        started = false
        active?.stop()
        active = null
        secondary.stopListening()
    }

    private fun reconcile() {
        val s = state
        val want = started && enabled && s != null && posture != Posture.Folded
        val next: CoverScreenPresenter? = when {
            !want -> null
            rear.isAvailable -> rear
            secondary.hasCandidate() -> secondary
            else -> null
        }
        if (next !== active) {
            active?.stop()
            active = next
        }
        when {
            next != null && s != null -> next.start(s)
            want -> onStatus(Status.Unavailable("no rear display area and no secondary display"))
            else -> if (active == null) onStatus(Status.Idle)
        }
    }
}
