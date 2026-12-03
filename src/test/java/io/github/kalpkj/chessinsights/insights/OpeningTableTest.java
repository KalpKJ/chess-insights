package io.github.kalpkj.chessinsights.insights;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Which openings the page shows, and in what order. Plain unit tests. */
class OpeningTableTest {

    // Scores: Pirc 60%, Italian 75%, French 50%, Dutch 75%, Caro-Kann 100%.
    private static final OpeningRow PIRC = new OpeningRow("Pirc Defense", "black", 10, 5, 2, 3);
    private static final OpeningRow ITALIAN = new OpeningRow("Italian Game", "white", 8, 6, 0, 2);
    private static final OpeningRow FRENCH = new OpeningRow("French Defense", "black", 8, 4, 0, 4);
    private static final OpeningRow DUTCH = new OpeningRow("Dutch Defense", "black", 8, 5, 2, 1);
    private static final OpeningRow CARO_KANN = new OpeningRow("Caro-Kann Defense", "black", 4, 4, 0, 0);
    private static final OpeningRow RARE = new OpeningRow("Grob Opening", "white", 1, 0, 0, 1);

    private static final List<OpeningRow> ROWS = List.of(CARO_KANN, DUTCH, FRENCH, RARE, ITALIAN, PIRC);

    @Test
    void scoresAWinAsOneAndADrawAsAHalf() {
        assertThat(PIRC.score()).isCloseTo(60.0, within(0.001));
        assertThat(PIRC.percentages()).containsExactly(50, 20, 30);
    }

    @Test
    void hidesOpeningsWithFewerThanFiveGamesAndCountsThem() {
        OpeningTable table = OpeningTable.of(ROWS, OpeningSort.GAMES);

        assertThat(table.shown()).doesNotContain(CARO_KANN, RARE);
        assertThat(table.hiddenOpenings()).isEqualTo(2);
        assertThat(table.hiddenGames()).isEqualTo(5);
    }

    @Test
    void showsAnOpeningWithExactlyFiveGames() {
        OpeningRow five = new OpeningRow("Scotch Game", "white", 5, 1, 0, 4);

        assertThat(OpeningTable.of(List.of(five), OpeningSort.GAMES).shown()).containsExactly(five);
    }

    @Test
    void sortsByGamesThenScoreThenName() {
        OpeningTable table = OpeningTable.of(ROWS, OpeningSort.GAMES);

        // 10 games first; of the 8s, the higher score first; Dutch and
        // Italian tie on both, so A to Z.
        assertThat(table.shown()).containsExactly(PIRC, DUTCH, ITALIAN, FRENCH);
    }

    @Test
    void sortsByScoreThenGamesThenName() {
        OpeningTable table = OpeningTable.of(ROWS, OpeningSort.SCORE);

        assertThat(table.shown()).containsExactly(DUTCH, ITALIAN, PIRC, FRENCH);
    }

    @ParameterizedTest(name = "\"{0}\" sorts by {1}")
    @CsvSource(nullValues = "null", value = {
            "games, GAMES",
            "score, SCORE",
            "SCORE, SCORE",
            "null,  GAMES",   // no ?sort= at all
            "rating, GAMES",  // anything else: the default, not an error page
    })
    void readsTheSortFromTheAddress(String value, OpeningSort expected) {
        assertThat(OpeningSort.from(value)).isEqualTo(expected);
    }
}
