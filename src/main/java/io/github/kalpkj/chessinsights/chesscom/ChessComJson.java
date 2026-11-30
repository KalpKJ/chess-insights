package io.github.kalpkj.chessinsights.chesscom;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * The shapes of Chess.com's JSON, exactly as it sends them (snake_case names,
 * times as seconds). Kept apart from ChessComGame so the rest of the app never
 * sees Chess.com's naming; if their API changes, only this file changes.
 *
 * Fields we don't use (accuracies, tcn, fen, ...) are ignored.
 */
final class ChessComJson {

    private ChessComJson() {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Archives(List<String> archives) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Games(List<Game> games) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Game(
            UUID uuid,
            String url,
            String pgn,
            @JsonProperty("time_control") String timeControl,
            @JsonProperty("time_class") String timeClass,
            String rules,
            boolean rated,
            @JsonProperty("end_time") long endTime,
            Player white,
            Player black) {

        ChessComGame toGame() {
            return new ChessComGame(uuid, url, pgn, timeControl, timeClass, rules, rated,
                    Instant.ofEpochSecond(endTime), white.toPlayer(), black.toPlayer());
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Player(UUID uuid, String username, int rating, String result) {

        ChessComPlayer toPlayer() {
            return new ChessComPlayer(uuid, username, rating, result);
        }
    }
}
