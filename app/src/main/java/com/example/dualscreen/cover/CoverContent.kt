package com.example.dualscreen.cover

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import com.example.dualscreen.R
import com.example.dualscreen.book.CoverState
import com.example.dualscreen.databinding.CoverBookBinding

/**
 * Builds and binds the cover-screen UI. Shared by every [CoverScreenPresenter] backend.
 *
 * The [context] MUST be the context of the target display (Presentation context or the
 * WindowArea session context) so resources resolve with the cover display's density/size.
 */
class CoverContent(context: Context) {
    private val binding = CoverBookBinding.inflate(LayoutInflater.from(context))

    val view: View get() = binding.root

    fun bind(state: CoverState) {
        val book = state.book
        binding.coverRoot.setBackgroundColor(book.coverColor)
        binding.coverTitle.text = book.title
        binding.coverAuthor.text = book.author
        binding.coverYear.text = book.year
        binding.coverProgress.max = state.pageCount
        binding.coverProgress.progress = state.pageNumber
        binding.coverPage.text = view.context.getString(R.string.page_of, state.pageNumber, state.pageCount)
    }
}
