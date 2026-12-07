package com.example.dualscreen.posture

import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowLayoutInfo

sealed interface Posture {
    /** A hinge is reported across our window: the inner screen is open. */
    data class Unfolded(val state: FoldingFeature.State, val orientation: FoldingFeature.Orientation) : Posture

    /** We have seen a hinge before but none now: the app is on the cover screen, device closed. */
    data object Folded : Posture

    /** No hinge ever reported: not a foldable (or Extensions missing). */
    data object NoHinge : Posture

    companion object {
        /**
         * WindowManager only reports a [FoldingFeature] while the window spans the hinge, i.e.
         * the device is open (FLAT or HALF_OPENED). On a book-style foldable the cover screen
         * has no hinge, so "no feature" after having seen one means "folded".
         */
        fun from(info: WindowLayoutInfo, hingeSeenBefore: Boolean): Posture {
            val fold = info.displayFeatures.filterIsInstance<FoldingFeature>().firstOrNull()
            return when {
                fold != null -> Unfolded(fold.state, fold.orientation)
                hingeSeenBefore -> Folded
                else -> NoHinge
            }
        }
    }
}
