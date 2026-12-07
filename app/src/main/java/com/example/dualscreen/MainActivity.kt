package com.example.dualscreen

import android.os.Bundle
import android.view.WindowManager
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.window.layout.WindowInfoTracker
import com.example.dualscreen.book.CoverState
import com.example.dualscreen.book.SampleBooks
import com.example.dualscreen.cover.CoverScreenCoordinator
import com.example.dualscreen.cover.CoverScreenPresenter.Status
import com.example.dualscreen.databinding.ActivityMainBinding
import com.example.dualscreen.posture.Posture
import kotlinx.coroutines.launch

/**
 * Inner (main) display: the readable page text.
 * Outer (cover) display: the book's cover + reading progress, via [CoverScreenCoordinator].
 */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var cover: CoverScreenCoordinator

    private val book = SampleBooks.prideAndPrejudice
    private var pageIndex = 0
    private var hingeSeen = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        pageIndex = savedInstanceState?.getInt(KEY_PAGE) ?: 0
        hingeSeen = savedInstanceState?.getBoolean(KEY_HINGE) ?: false

        cover = CoverScreenCoordinator(this, ::renderCoverStatus)
        cover.enabled = binding.coverToggle.isChecked

        binding.bookTitle.text = book.title
        binding.prevButton.setOnClickListener { goTo(pageIndex - 1) }
        binding.nextButton.setOnClickListener { goTo(pageIndex + 1) }
        binding.coverToggle.setOnCheckedChangeListener { _, checked -> cover.enabled = checked }

        observePosture()
        goTo(pageIndex)
    }

    override fun onStart() {
        super.onStart()
        cover.onStart()
    }

    override fun onStop() {
        // Release the cover display whenever we are not visible on the inner one.
        cover.onStop()
        super.onStop()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(KEY_PAGE, pageIndex)
        outState.putBoolean(KEY_HINGE, hingeSeen)
    }

    private fun observePosture() {
        val tracker = WindowInfoTracker.getOrCreate(this)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                tracker.windowLayoutInfo(this@MainActivity).collect { info ->
                    val posture = Posture.from(info, hingeSeen)
                    if (posture is Posture.Unfolded) hingeSeen = true
                    binding.postureStatus.text = when (posture) {
                        is Posture.Unfolded -> getString(
                            R.string.status_unfolded,
                            "${posture.state}, ${posture.orientation}",
                        )
                        Posture.Folded -> getString(R.string.status_folded)
                        Posture.NoHinge -> "No hinge reported"
                    }
                    cover.posture = posture
                }
            }
        }
    }

    private fun goTo(index: Int) {
        pageIndex = index.coerceIn(0, book.pages.lastIndex)
        binding.pageText.text = book.pages[pageIndex]
        binding.pageIndicator.text = getString(R.string.page_of, pageIndex + 1, book.pages.size)
        binding.prevButton.isEnabled = pageIndex > 0
        binding.nextButton.isEnabled = pageIndex < book.pages.lastIndex
        cover.state = CoverState(book, pageIndex)
    }

    private fun renderCoverStatus(status: Status) {
        binding.coverStatus.text = when (status) {
            Status.Idle -> getString(R.string.status_cover_off)
            Status.Starting -> "Starting cover screen…"
            is Status.Showing -> if (status.displayId != null) {
                getString(R.string.status_cover_presentation, status.displayId)
            } else {
                getString(R.string.status_cover_rear)
            }
            is Status.Unavailable -> getString(R.string.status_cover_unavailable, status.reason)
        }
    }

    private companion object {
        const val KEY_PAGE = "page"
        const val KEY_HINGE = "hinge_seen"
    }
}
