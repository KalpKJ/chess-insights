package io.github.kalpkj.chessinsights.insights;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * A move judged by the winning chances it gives up, as Lichess does: the
 * position before it against the position after, both from the mover's side.
 */
class MoveQualityTest {

    @Test
    void theEnginesOwnMoveIsBest() {
        assertThat(MoveQuality.of("Nf3", "g1f3", "g1f3", 50, -40)).isEqualTo(MoveQuality.BEST);
    }

    @Test
    void aMoveThatKeepsTheBalanceIsGood() {
        assertThat(MoveQuality.of("Nc3", "b1c3", "g1f3", 50, -30)).isEqualTo(MoveQuality.GOOD);
    }

    @Test
    void ranksLossesFromInaccuracyToBlunder() {
        assertThat(MoveQuality.of("a3", "a2a3", "g1f3", 0, 60)).isEqualTo(MoveQuality.INACCURACY);
        assertThat(MoveQuality.of("a3", "a2a3", "g1f3", 0, 120)).isEqualTo(MoveQuality.MISTAKE);
        assertThat(MoveQuality.of("a3", "a2a3", "g1f3", 50, 250)).isEqualTo(MoveQuality.BLUNDER);
    }

    @Test
    void losingAWonGameByLittleIsNoBlunder() {
        // +8 to +6 pawns: still winning, so little winning chance is lost.
        assertThat(MoveQuality.of("Kh1", "g1h1", "d1d8", 800, -600)).isEqualTo(MoveQuality.GOOD);
    }

    @Test
    void checkmateIsBest() {
        assertThat(MoveQuality.of("Qh7#", "d3h7", null, 99_998, -100_000)).isEqualTo(MoveQuality.BEST);
    }

    @Test
    void isUnknownUntilBothPositionsAreReviewed() {
        assertThat(MoveQuality.of("Nf3", "g1f3", "g1f3", null, -40)).isNull();
        assertThat(MoveQuality.of("Nc3", "b1c3", "g1f3", 50, null)).isNull();
    }

    @Test
    void hasAWordAndASignForEach() {
        assertThat(MoveQuality.BLUNDER.word()).isEqualTo("blunder");
        assertThat(MoveQuality.BLUNDER.sign()).isEqualTo("??");
        assertThat(MoveQuality.MISTAKE.sign()).isEqualTo("?");
        assertThat(MoveQuality.INACCURACY.sign()).isEqualTo("?!");
    }
}
