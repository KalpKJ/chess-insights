package io.github.kalpkj.chessinsights.players;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import io.github.kalpkj.chessinsights.testsupport.TestData;

/**
 * The imported players' SQL against the real test database. Each test is
 * rolled back afterwards, so it starts from no games and no players.
 */
@JdbcTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
class JdbcImportedPlayerRepositoryTest {

    private static final UUID ALICE = UUID.fromString("aaaaaaaa-0000-4000-8000-000000000001");
    private static final Instant MONDAY = Instant.parse("2026-11-30T18:00:00Z");
    private static final Instant WEDNESDAY = Instant.parse("2026-12-02T20:30:00Z");

    @Autowired
    private JdbcTemplate jdbc;

    private TestData data;
    private ImportedPlayerRepository repository;
    private long alice;
    private long bob;

    @BeforeEach
    void aliceAndBobPlayedTwoGames() {
        jdbc.update("DELETE FROM games");
        jdbc.update("DELETE FROM players");
        data = new TestData(jdbc);
        repository = new JdbcImportedPlayerRepository(jdbc);
        alice = data.insertPlayer(ALICE, "Alice_Test");
        bob = data.insertPlayer("bob_test");
        insertGame(alice, bob, "2026-10-02T22:05:06Z");
        insertGame(bob, alice, "2026-11-15T09:00:00Z");
    }

    // --- recording an import ---

    @Test
    void recordsAPlayersFirstImport() {
        repository.recordImport(ALICE, MONDAY);

        assertThat(repository.findByUsername("Alice_Test")).hasValueSatisfying(player -> {
            assertThat(player.firstImportedAt()).isEqualTo(MONDAY);
            assertThat(player.lastImportedAt()).isEqualTo(MONDAY);
        });
    }

    @Test
    void anotherImportKeepsTheFirstTimeAndMovesTheLast() {
        repository.recordImport(ALICE, MONDAY);
        repository.recordImport(ALICE, WEDNESDAY);

        assertThat(repository.findByUsername("Alice_Test")).hasValueSatisfying(player -> {
            assertThat(player.firstImportedAt()).isEqualTo(MONDAY);
            assertThat(player.lastImportedAt()).isEqualTo(WEDNESDAY);
        });
    }

    @Test
    void recordsNothingForAPlayerWithNoStoredGames() {
        // Nobody with this id is in the players table: they had no games to store.
        repository.recordImport(UUID.randomUUID(), MONDAY);

        assertThat(repository.findAll()).isEmpty();
    }

    @Test
    void refusesALastImportBeforeTheFirst() {
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO imported_players (player_id, first_imported_at, last_imported_at) VALUES (?, ?, ?)",
                alice, OffsetDateTime.parse("2026-12-02T00:00:00Z"), OffsetDateTime.parse("2026-11-30T00:00:00Z")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    // --- reading them back ---

    @Test
    void listsOnlyImportedPlayersWithTheirGamesAndLatestGame() {
        repository.recordImport(ALICE, MONDAY);

        assertThat(repository.findAll()).containsExactly(new ImportedPlayer(
                "Alice_Test", 2, Instant.parse("2026-11-15T09:00:00Z"), MONDAY, MONDAY));
    }

    @Test
    void findsAPlayerWhateverTheCaseOfTheirName() {
        repository.recordImport(ALICE, MONDAY);

        assertThat(repository.findByUsername("alice_test")).map(ImportedPlayer::username).hasValue("Alice_Test");
    }

    @Test
    void findsNobodyWhoWasNeverImported() {
        // Bob is in the database, as Alice's opponent, but was never imported.
        repository.recordImport(ALICE, MONDAY);

        assertThat(repository.findByUsername("bob_test")).isEmpty();
    }

    private void insertGame(long white, long black, String endedAt) {
        Map<String, Object> game = TestData.aGame(white, black);
        game.put("ended_at", OffsetDateTime.parse(endedAt));
        data.insertGame(game);
    }
}
