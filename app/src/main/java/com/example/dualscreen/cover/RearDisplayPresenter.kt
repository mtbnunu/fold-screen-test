package com.example.dualscreen.cover

import android.app.Activity
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.window.area.WindowAreaCapability
import androidx.window.area.WindowAreaController
import androidx.window.area.WindowAreaInfo
import androidx.window.area.WindowAreaPresentationSessionCallback
import androidx.window.area.WindowAreaSessionPresenter
import com.example.dualscreen.book.CoverState
import com.example.dualscreen.cover.CoverScreenPresenter.Status
import kotlinx.coroutines.launch

/**
 * Backend #1 (preferred): Jetpack WindowManager's [WindowAreaController] with
 * [WindowAreaCapability.Operation.OPERATION_PRESENT_ON_AREA].
 *
 * This is the platform-sanctioned way to light up the *rear-facing* (cover) panel of a
 * book-style foldable while the activity keeps running on the inner panel. The OEM's
 * WindowManager Extensions power the cover on, host our view in a presentation window
 * there, and power it off again when the session closes. It is what the "Dual Screen"
 * camera preview on Pixel Fold uses; availability on other OEMs depends on their
 * Extensions implementation (reported via [WindowAreaCapability.Status]).
 */
class RearDisplayPresenter<A>(
    private val activity: A,
    private val onStatus: (Status) -> Unit,
    private val onAvailabilityChanged: (Boolean) -> Unit,
) : CoverScreenPresenter where A : Activity, A : LifecycleOwner {

    private val controller = WindowAreaController.getOrCreate()
    private val executor = ContextCompat.getMainExecutor(activity)

    private var rearArea: WindowAreaInfo? = null
    private var capabilityStatus: WindowAreaCapability.Status =
        WindowAreaCapability.Status.WINDOW_AREA_STATUS_UNSUPPORTED

    private var session: WindowAreaSessionPresenter? = null
    private var content: CoverContent? = null
    private var wanted: CoverState? = null
    private var starting = false

    val isAvailable: Boolean
        get() = capabilityStatus == WindowAreaCapability.Status.WINDOW_AREA_STATUS_AVAILABLE ||
            capabilityStatus == WindowAreaCapability.Status.WINDOW_AREA_STATUS_ACTIVE

    /** Observe rear-display capability for as long as [activity] is STARTED. */
    fun observe() {
        activity.lifecycleScope.launch {
            activity.repeatOnLifecycle(Lifecycle.State.STARTED) {
                controller.windowAreaInfos.collect { infos ->
                    val area = infos.firstOrNull { it.type == WindowAreaInfo.Type.TYPE_REAR_FACING }
                    val newStatus = area
                        ?.getCapability(WindowAreaCapability.Operation.OPERATION_PRESENT_ON_AREA)
                        ?.status
                        ?: WindowAreaCapability.Status.WINDOW_AREA_STATUS_UNSUPPORTED
                    val wasAvailable = isAvailable
                    rearArea = area
                    capabilityStatus = newStatus
                    Log.d(TAG, "rear area=${area != null} status=$newStatus")
                    if (wasAvailable != isAvailable) onAvailabilityChanged(isAvailable)
                    maybeStartSession()
                }
            }
        }
    }

    override fun start(state: CoverState) {
        wanted = state
        if (session != null) {
            content?.bind(state)
        } else {
            maybeStartSession()
        }
    }

    override fun update(state: CoverState) {
        wanted = state
        content?.bind(state)
    }

    override fun stop() {
        wanted = null
        val s = session
        if (s != null) {
            s.close() // onSessionEnded() clears state
        } else {
            // A session may be active from a previous activity instance (e.g. recreation).
            rearArea?.getActiveSession(WindowAreaCapability.Operation.OPERATION_PRESENT_ON_AREA)?.close()
            onStatus(Status.Idle)
        }
    }

    private fun maybeStartSession() {
        val state = wanted ?: return
        val area = rearArea
        if (session != null || starting) return
        if (area == null || capabilityStatus != WindowAreaCapability.Status.WINDOW_AREA_STATUS_AVAILABLE) {
            onStatus(Status.Unavailable("rear display status: $capabilityStatus"))
            return
        }
        starting = true
        onStatus(Status.Starting)
        controller.presentContentOnWindowArea(
            area.token,
            activity,
            executor,
            object : WindowAreaPresentationSessionCallback {
                override fun onSessionStarted(session: WindowAreaSessionPresenter) {
                    starting = false
                    this@RearDisplayPresenter.session = session
                    // Inflate with the session's context: it carries the cover display's
                    // configuration (density, size), not the inner screen's.
                    val c = CoverContent(session.context)
                    c.view.keepScreenOn = true
                    content = c
                    session.setContentView(c.view)
                    val state = wanted
                    if (state == null) {
                        // stop() was called while the session was being set up.
                        session.close()
                        return
                    }
                    c.bind(state)
                    onStatus(Status.Showing(BACKEND, null))
                }

                override fun onContainerVisibilityChanged(isVisible: Boolean) {
                    Log.d(TAG, "cover container visible=$isVisible")
                }

                override fun onSessionEnded(t: Throwable?) {
                    starting = false
                    session = null
                    content = null
                    if (t != null) {
                        Log.w(TAG, "rear display session ended with error", t)
                        onStatus(Status.Unavailable(t.message ?: t.javaClass.simpleName))
                    } else {
                        onStatus(Status.Idle)
                    }
                }
            },
        )
    }

    companion object {
        const val BACKEND = "rear-display"
        private const val TAG = "RearDisplay"
    }
}
