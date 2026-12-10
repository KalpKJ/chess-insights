package io.github.kalpkj.chessinsights.insights;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

/** A player's results added up by colour, for the dashboard. Plain unit tests. */
class ColourScoreTest {

    @Test
    void addsUpEachColourAcrossTimeControlsWhiteFirst() {
        List<ColourScore> scores = ColourScore.of(List.of(
                new ResultRow("black", "blitz", 5, 1, 0, 4),
                new ResultRow("white", "blitz", 10, 5, 0, 5),
                new ResultRow("white", "rapid", 10, 6, 2, 2)));

        assertThat(scores).containsExactly(
                new ColourScore("white", 20, 11, 2, 7),
                new ColourScore("black", 5, 1, 0, 4));
        assertThat(scores.get(0).score()).isEqualTo(60.0);
    }

    @Test
    void leavesOutAColourWithNoGames() {
        assertThat(ColourScore.of(List.of(new ResultRow("black", "blitz", 5, 1, 0, 4))))
                .extracting(ColourScore::color).containsExactly("black");
    }
}
