package io.github.kalpkj.chessinsights.players;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Answers {@link ImportedPlayerRepository} with SQL. */
@Repository
class JdbcImportedPlayerRepository implements ImportedPlayerRepository {

    // INSERT ... SELECT: the row is made from the player found by their
    // Chess.com id. No such player means the SELECT finds no row, so
    // nothing is inserted (rather than breaking the foreign key).
    // On a repeat import only last_imported_at changes.
    private static final String RECORD = """
            INSERT INTO imported_players (player_id, first_imported_at, last_imported_at)
            SELECT id, ?, ?
            FROM players
            WHERE chess_com_uuid = ?
            ON CONFLICT (player_id) DO UPDATE SET last_imported_at = EXCLUDED.last_imported_at
            """;

    // LEFT JOIN, so a player with no games would still be listed, with 0.
    // count(pg.game_id) counts only matched rows; count(*) would count 1.
    private static final String SUMMARIES = """
            SELECT p.username,
                   count(pg.game_id) AS games,
                   max(pg.ended_at)  AS latest_ended_at,
                   ip.first_imported_at,
                   ip.last_imported_at
            FROM imported_players ip
            JOIN players p             ON p.id = ip.player_id
            LEFT JOIN player_games pg  ON pg.player_id = ip.player_id
            %s
            GROUP BY p.id, p.username, ip.first_imported_at, ip.last_imported_at
            ORDER BY lower(p.username)
            """;

    private final JdbcTemplate jdbc;

    JdbcImportedPlayerRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void recordImport(UUID chessComUuid, Instant at) {
        OffsetDateTime time = at.atOffset(ZoneOffset.UTC);
        jdbc.update(RECORD, time, time, chessComUuid);
    }

    @Override
    public List<ImportedPlayer> findAll() {
        return jdbc.query(SUMMARIES.formatted(""), JdbcImportedPlayerRepository::summary);
    }

    @Override
    public Optional<ImportedPlayer> findByUsername(String username) {
        // Chess.com usernames don't depend on case: "alice_test" is "Alice_Test".
        return jdbc.query(SUMMARIES.formatted("WHERE lower(p.username) = lower(?)"),
                        JdbcImportedPlayerRepository::summary, username)
                .stream().findFirst();
    }

    private static ImportedPlayer summary(ResultSet row, int rowNumber) throws SQLException {
        return new ImportedPlayer(
                row.getString("username"),
                row.getLong("games"),
                instant(row.getObject("latest_ended_at", OffsetDateTime.class)),
                instant(row.getObject("first_imported_at", OffsetDateTime.class)),
                instant(row.getObject("last_imported_at", OffsetDateTime.class)));
    }

    private static Instant instant(OffsetDateTime time) {
        return time == null ? null : time.toInstant();
    }
}
