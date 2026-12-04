package io.github.kalpkj.chessinsights.importing;

import java.time.Clock;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import io.github.kalpkj.chessinsights.chesscom.ChessComClient;
import io.github.kalpkj.chessinsights.chesscom.ChessComGame;
import io.github.kalpkj.chessinsights.chesscom.ChessComPlayer;
import io.github.kalpkj.chessinsights.games.GameRepository;
import io.github.kalpkj.chessinsights.games.NewGame;
import io.github.kalpkj.chessinsights.importing.ImportSummary.FailedGame;
import io.github.kalpkj.chessinsights.players.ImportedPlayerRepository;

/**
 * Imports all of a player's Chess.com games: download each month, keep the
 * games worth keeping, read their moves, save them.
 *
 * The rules:
 * - aborted games and chess variants are skipped;
 * - a game that can't be read or understood is counted as failed, and the
 *   import carries on with the rest (each game is saved in its own
 *   transaction, so a failure never undoes the others);
 * - games stored by an earlier import are recognised and left alone;
 * - the player is remembered as imported, so the insights know whose games
 *   these are;
 * - if any game was new, {@link GamesImported} is announced, last, once
 *   everything is saved.
 */
@Service
public class GameImportService implements GameImporter {

    private final ChessComClient chessCom;
    private final PgnReader pgnReader;
    private final GameRepository games;
    private final ImportedPlayerRepository importedPlayers;
    private final Clock clock;
    private final ApplicationEventPublisher events;

    GameImportService(ChessComClient chessCom, PgnReader pgnReader, GameRepository games,
            ImportedPlayerRepository importedPlayers, Clock clock, ApplicationEventPublisher events) {
        this.chessCom = chessCom;
        this.pgnReader = pgnReader;
        this.games = games;
        this.importedPlayers = importedPlayers;
        this.clock = clock;
        this.events = events;
    }

    @Override
    public ImportSummary importGames(String username, ImportListener listener) {
        int added = 0;
        int alreadyStored = 0;
        int skipped = 0;
        List<FailedGame> failures = new ArrayList<>();
        UUID player = null;

        List<YearMonth> months = chessCom.archiveMonths(username);
        for (int m = 0; m < months.size(); m++) {
            YearMonth month = months.get(m);
            listener.monthStarted(month, m + 1, months.size());
            for (ChessComGame game : chessCom.games(username, month)) {
                if (player == null) {
                    player = idOf(username, game);
                }
                if (!ChessComGames.isImportable(game)) {
                    skipped++;
                    continue;
                }
                try {
                    NewGame newGame = ChessComGames.toNewGame(game, pgnReader.movesOf(game.pgn()));
                    boolean isNew = games.save(newGame);
                    if (isNew) {
                        added++;
                    } else {
                        alreadyStored++;
                    }
                    listener.gameSaved(isNew);
                } catch (UnreadablePgnException | ChessComGames.UnknownResultException e) {
                    failures.add(new FailedGame(game.url(), e.getMessage()));
                }
            }
        }
        if (player != null) {
            importedPlayers.recordImport(player, clock.instant());
        }
        if (added > 0) {
            events.publishEvent(new GamesImported(username, added));
        }
        return new ImportSummary(added, alreadyStored, skipped, failures);
    }

    /**
     * The Chess.com id of whichever side of the game is the imported player.
     * Matched by name in any case: Chess.com treats "alice" and "Alice" as the
     * same player. Null if neither side matches.
     */
    private static UUID idOf(String username, ChessComGame game) {
        for (ChessComPlayer side : List.of(game.white(), game.black())) {
            if (side.username().equalsIgnoreCase(username)) {
                return side.uuid();
            }
        }
        return null;
    }
}
