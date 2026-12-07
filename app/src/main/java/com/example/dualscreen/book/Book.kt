package com.example.dualscreen.book

import androidx.annotation.ColorInt

data class Book(
    val title: String,
    val author: String,
    val year: String,
    @ColorInt val coverColor: Int,
    val pages: List<String>,
)

/** What the cover screen needs to know; kept separate so the cover never touches page text. */
data class CoverState(
    val book: Book,
    val pageIndex: Int,
) {
    val pageNumber: Int get() = pageIndex + 1
    val pageCount: Int get() = book.pages.size
}

object SampleBooks {
    /** Public-domain excerpt (Jane Austen, 1813). */
    val prideAndPrejudice = Book(
        title = "Pride and Prejudice",
        author = "Jane Austen",
        year = "1813",
        coverColor = 0xFF3B2A4A.toInt(),
        pages = listOf(
            "It is a truth universally acknowledged, that a single man in possession " +
                "of a good fortune, must be in want of a wife.\n\nHowever little known the " +
                "feelings or views of such a man may be on his first entering a " +
                "neighbourhood, this truth is so well fixed in the minds of the surrounding " +
                "families, that he is considered the rightful property of some one or other " +
                "of their daughters.",
            "“My dear Mr. Bennet,” said his lady to him one day, “have you heard " +
                "that Netherfield Park is let at last?”\n\nMr. Bennet replied that he " +
                "had not.\n\n“But it is,” returned she; “for Mrs. Long has just " +
                "been here, and she told me all about it.”\n\nMr. Bennet made no answer.",
            "“Do you not want to know who has taken it?” cried his wife impatiently." +
                "\n\n“You want to tell me, and I have no objection to hearing it.”" +
                "\n\nThis was invitation enough.",
        ),
    )
}
