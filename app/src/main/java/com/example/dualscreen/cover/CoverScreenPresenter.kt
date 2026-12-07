package com.example.dualscreen.cover

import com.example.dualscreen.book.CoverState

/** A way of putting distinct content on the outer/cover display while the inner display is in use. */
interface CoverScreenPresenter {

    sealed interface Status {
        data object Idle : Status
        data object Starting : Status
        /** [displayId] is null when the platform does not expose one (WindowArea sessions). */
        data class Showing(val backend: String, val displayId: Int?) : Status
        data class Unavailable(val reason: String) : Status
    }

    /** Begin presenting. Safe to call repeatedly; no-op if already showing. */
    fun start(state: CoverState)

    /** Push new state to the cover while it is showing. */
    fun update(state: CoverState)

    /** Tear down the cover content and release the display. */
    fun stop()
}
