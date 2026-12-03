package io.github.kalpkj.chessinsights.insights;

import java.util.Comparator;
import java.util.Locale;

/** The orders the results-by-opening page offers, biggest first. */
public enum OpeningSort {

    /** Most played first; then higher score, then A to Z. */
    GAMES(Comparator.comparingInt(OpeningRow::games).reversed()
            .thenComparing(Comparator.comparingDouble(OpeningRow::score).reversed())),

    /** Highest score first; then more games, then A to Z. */
    SCORE(Comparator.comparingDouble(OpeningRow::score).reversed()
            .thenComparing(Comparator.comparingInt(OpeningRow::games).reversed()));

    private final Comparator<OpeningRow> order;

    OpeningSort(Comparator<OpeningRow> order) {
        // A to Z last, so ties always come out the same way.
        this.order = order.thenComparing(OpeningRow::opening);
    }

    Comparator<OpeningRow> order() {
        return order;
    }

    /** The value in the address: "games" or "score". */
    public String param() {
        return name().toLowerCase(Locale.ROOT);
    }

    /**
     * Reads ?sort= from the address. Anything missing or unknown means the
     * default, so a mistyped link still shows the page.
     */
    public static OpeningSort from(String value) {
        for (OpeningSort sort : values()) {
            if (sort.name().equalsIgnoreCase(value)) {
                return sort;
            }
        }
        return GAMES;
    }
}
