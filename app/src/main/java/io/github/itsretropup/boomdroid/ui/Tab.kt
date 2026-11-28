package io.github.itsretropup.boomdroid.ui

/**
 * The two tabs at the top of the launcher. LB and RB move between them.
 *
 * An enum is a fixed list of values. Using one (instead of, say, the numbers 0 and 1) means
 * the compiler stops us from ever asking for a tab that doesn't exist.
 */
enum class Tab(val label: String) {
    Home("Home"),
    Games("Games");

    /** The tab to the right, for RB. At the last tab it stays put rather than wrapping round. */
    fun next(): Tab = entries.getOrElse(ordinal + 1) { this }

    /** The tab to the left, for LB. */
    fun previous(): Tab = entries.getOrElse(ordinal - 1) { this }
}
