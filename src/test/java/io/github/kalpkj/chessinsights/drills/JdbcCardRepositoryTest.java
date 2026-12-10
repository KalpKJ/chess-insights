package io.github.kalpkj.chessinsights.drills;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import io.github.kalpkj.chessinsights.testsupport.TestData;

@JdbcTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
class JdbcCardRepositoryTest {

    private static final String AFTER_E4_E5 = "rnbqkbnr/pppp1ppp/8/4p3/4P3/8/PPPP1PPP/RNBQKBNR w KQkq -";
    private static final String AFTER_E4 = "rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq -";
    private static final Instant NOON = Instant.parse("2026-12-10T12:00:00Z");

    @Autowired
    private JdbcTemplate jdbc;

    private CardRepository cards;
    private long alice;
    private long bob;
    private long afterE4E5;
    private long afterE4;

    @BeforeEach
    void playersAndPositions() {
        jdbc.update("DELETE FROM games");
        jdbc.update("DELETE FROM players");
        jdbc.update("DELETE FROM positions");
        TestData data = new TestData(jdbc);
        cards = new JdbcCardRepository(jdbc);
        alice = data.insertPlayer("Alice_Test");
        bob = data.insertPlayer("bob_test");
        afterE4E5 = data.insertPosition(AFTER_E4_E5);
        afterE4 = data.insertPosition(AFTER_E4);
    }

    @Test
    void addsACardOnlyOnce() {
        assertThat(cards.add(alice, "white", afterE4E5, 1.0, NOON)).isTrue();
        assertThat(cards.add(alice, "white", afterE4E5, 1.0, NOON.plusSeconds(60))).isFalse();

        assertThat(cards.cardsOf("Alice_Test")).singleElement()
                .satisfies(card -> assertThat(card.createdAt()).isEqualTo(NOON));
    }

    @Test
    void listsAPlayersCardsOldestFirst() {
        cards.add(alice, "black", afterE4, 1.0, NOON.plusSeconds(60));
        cards.add(alice, "white", afterE4E5, 1.0, NOON);
        cards.add(bob, "white", afterE4E5, 1.0, NOON);

        assertThat(cards.cardsOf("alice_test"))
                .extracting(DrillCard::color, DrillCard::positionId)
                .containsExactly(org.assertj.core.groups.Tuple.tuple("white", afterE4E5),
                                 org.assertj.core.groups.Tuple.tuple("black", afterE4));
    }

    @Test
    void keepsTheLeaksLatestCostOnTheCard() {
        cards.add(alice, "white", afterE4E5, 1.0, NOON);
        cards.add(alice, "white", afterE4E5, 3.5, NOON.plusSeconds(60));

        assertThat(jdbc.queryForObject("SELECT cost FROM drill_cards", Double.class)).isEqualTo(3.5);
    }
}
