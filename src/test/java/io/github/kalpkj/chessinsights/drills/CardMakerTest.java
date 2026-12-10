package io.github.kalpkj.chessinsights.drills;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import io.github.kalpkj.chessinsights.analysis.LeaksAnalysed;
import io.github.kalpkj.chessinsights.insights.LeakPosition;

class CardMakerTest {

    private static final Instant NOON = Instant.parse("2026-12-10T12:00:00Z");

    private final List<LeakPosition> leaks = new ArrayList<>();
    private final FakeCardRepository cards = new FakeCardRepository();
    private final CardMaker maker = new CardMaker(() -> leaks, cards, Clock.fixed(NOON, ZoneOffset.UTC));

    @Test
    void makesACardWhereTheUsualMoveLosesMoreThanThirtyCentipawns() {
        leaks.add(new LeakPosition(7, "white", 1, "fen", "d1h5", 65));

        assertThat(maker.makeCards()).isEqualTo(1);
        assertThat(cards.added).containsExactly("7 white 1");
        assertThat(cards.cardsOf("anyone").get(0).createdAt()).isEqualTo(NOON);
    }

    @Test
    void makesNoCardWhereTheUsualMoveIsFineOrNotYetJudged() {
        leaks.add(new LeakPosition(7, "white", 1, "fen", "g1f3", 30));   // fine
        leaks.add(new LeakPosition(7, "white", 2, "fen", "g1f3", null)); // not analysed yet
        leaks.add(new LeakPosition(7, "black", 3, "fen", null, null));   // every game ended there

        assertThat(maker.makeCards()).isZero();
        assertThat(cards.added).isEmpty();
    }

    @Test
    void countsOnlyTheCardsItHadntMadeBefore() {
        leaks.add(new LeakPosition(7, "white", 1, "fen", "d1h5", 65));
        maker.makeCards();
        leaks.add(new LeakPosition(7, "black", 2, "fen", "e7e5", 120));

        assertThat(maker.makeCards()).isEqualTo(1);
        assertThat(cards.added).containsExactly("7 white 1", "7 black 2");
    }

    @Test
    void makesCardsOnceTheLeaksHaveBeenAnalysed() {
        leaks.add(new LeakPosition(7, "white", 1, "fen", "d1h5", 65));

        maker.leaksAnalysed(new LeaksAnalysed());

        assertThat(cards.added).hasSize(1);
    }

    @Test
    void passesTheLeaksCostOnSoDueCardsCanGoMostCostlyFirst() {
        leaks.add(new LeakPosition(7, "white", 1, "fen", "d1h5", 65, 4.5));

        maker.makeCards();

        assertThat(cards.costs).containsExactly(4.5);
    }
}
