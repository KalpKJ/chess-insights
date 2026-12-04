package io.github.kalpkj.chessinsights.importing;

import java.time.YearMonth;

/**
 * Hears how an import is going, as it goes: so a page can show progress
 * while a long import runs (#52). Both methods do nothing unless overridden.
 */
public interface ImportListener {

    /** Hears nothing: for an import nobody is watching. */
    ImportListener NONE = new ImportListener() {
    };

    /** A month's games are about to be read. {@code number} counts from 1, of {@code of} months. */
    default void monthStarted(YearMonth month, int number, int of) {
    }

    /** A game was handled: {@code added} if it was new, false if it was already stored. */
    default void gameSaved(boolean added) {
    }
}
