package io.github.kalpkj.chessinsights.insights;

import java.util.List;

/**
 * The rows the results-by-opening page shows, in order, and what it hides.
 * An opening played fewer than {@link #MIN_GAMES} times says more about luck
 * than about the opening, so it's left out, but counted, so nothing vanishes
 * without a word.
 *
 * @param hiddenOpenings how many opening-and-colour rows were left out
 * @param hiddenGames    how many games those rows held
 */
public record OpeningTable(List<OpeningRow> shown, int hiddenOpenings, int hiddenGames, OpeningSort sort) {

    public static final int MIN_GAMES = 5;

    public static OpeningTable of(List<OpeningRow> rows, OpeningSort sort) {
        List<OpeningRow> shown = rows.stream()
                .filter(row -> row.games() >= MIN_GAMES)
                .sorted(sort.order())
                .toList();
        List<OpeningRow> hidden = rows.stream().filter(row -> row.games() < MIN_GAMES).toList();
        return new OpeningTable(shown, hidden.size(), hidden.stream().mapToInt(OpeningRow::games).sum(), sort);
    }

    /** For the template, which can't read static fields. */
    public int minGames() {
        return MIN_GAMES;
    }
}
