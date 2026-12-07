package io.github.kalpkj.chessinsights.insights;

import java.util.ArrayList;
import java.util.List;

/** A player's results with one colour, across every time control: the dashboard's scores (#25). */
public record ColourScore(String color, int games, int wins, int draws, int losses) implements Tally {

    /** Adds the results rows up by colour, White first; a colour with no games is left out. */
    public static List<ColourScore> of(List<ResultRow> rows) {
        List<ColourScore> scores = new ArrayList<>();
        for (String color : List.of("white", "black")) {
            List<ResultRow> mine = rows.stream().filter(row -> row.color().equals(color)).toList();
            if (!mine.isEmpty()) {
                scores.add(new ColourScore(color,
                        mine.stream().mapToInt(ResultRow::games).sum(),
                        mine.stream().mapToInt(ResultRow::wins).sum(),
                        mine.stream().mapToInt(ResultRow::draws).sum(),
                        mine.stream().mapToInt(ResultRow::losses).sum()));
            }
        }
        return scores;
    }
}
