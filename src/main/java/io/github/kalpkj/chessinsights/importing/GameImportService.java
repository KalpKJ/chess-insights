package io.github.kalpkj.chessinsights.importing;

import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;

import io.github.kalpkj.chessinsights.chesscom.ChessComClient;
import io.github.kalpkj.chessinsights.chesscom.ChessComGame;
import io.github.kalpkj.chessinsights.games.GameRepository;
import io.github.kalpkj.chessinsights.games.NewGame;
import io.github.kalpkj.chessinsights.importing.ImportSummary.FailedGame;

/**
 * Imports all of a player's Chess.com games: download each month, keep the
 * games worth keeping, read their moves, save them.
 *
 * The rules:
 * - aborted games and chess variants are skipped;
 * - a game that can't be read or understood is counted as failed, and the
 *   import carries on with the rest (each game is saved in its own
 *   transaction, so a failure never undoes the others);
 * - games stored by an earlier import are recognised and left alone.
 */
@Service
public class GameImportService {

    private final ChessComClient chessCom;
    private final PgnReader pgnReader;
    private final GameRepository games;

    GameImportService(ChessComClient chessCom, PgnReader pgnReader, GameRepository games) {
        this.chessCom = chessCom;
        this.pgnReader = pgnReader;
        this.games = games;
    }

    /**
     * @throws io.github.kalpkj.chessinsights.chesscom.ChessComPlayerNotFoundException if there's no such player
     * @throws io.github.kalpkj.chessinsights.chesscom.ChessComUnavailableException if Chess.com can't be reached
     */
    public ImportSummary importGames(String username) {
        int added = 0;
        int alreadyStored = 0;
        int skipped = 0;
        List<FailedGame> failures = new ArrayList<>();

        for (YearMonth month : chessCom.archiveMonths(username)) {
            for (ChessComGame game : chessCom.games(username, month)) {
                if (!ChessComGames.isImportable(game)) {
                    skipped++;
                    continue;
                }
                try {
                    NewGame newGame = ChessComGames.toNewGame(game, pgnReader.movesOf(game.pgn()));
                    if (games.save(newGame)) {
                        added++;
                    } else {
                        alreadyStored++;
                    }
                } catch (UnreadablePgnException | ChessComGames.UnknownResultException e) {
                    failures.add(new FailedGame(game.url(), e.getMessage()));
                }
            }
        }
        return new ImportSummary(added, alreadyStored, skipped, failures);
    }
}
