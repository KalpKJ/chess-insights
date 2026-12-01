package io.github.kalpkj.chessinsights.importing;

import java.util.List;
import java.util.Map;

import io.github.kalpkj.chessinsights.chesscom.ChessComGame;
import io.github.kalpkj.chessinsights.chesscom.ChessComPlayer;
import io.github.kalpkj.chessinsights.games.NewGame;
import io.github.kalpkj.chessinsights.games.NewPlayer;
import io.github.kalpkj.chessinsights.games.PlayedMove;

/**
 * The rules for turning a Chess.com game into one the database stores.
 *
 * Chess.com gives a result code per player ("win" for one side, "resigned"
 * for the other; "agreed" for both in a draw). The database stores the game's
 * result once ("1-0") and how it ended, in chess words ("resignation").
 */
final class ChessComGames {

    /** The loser's code, for decisive games. */
    private static final Map<String, String> DECISIVE_ENDINGS = Map.of(
            "checkmated", "checkmate",
            "resigned", "resignation",
            "timeout", "timeout",
            "abandoned", "abandonment");

    /** Both players' code, for draws. */
    private static final Map<String, String> DRAWN_ENDINGS = Map.of(
            "agreed", "agreement",
            "repetition", "repetition",
            "stalemate", "stalemate",
            "insufficient", "insufficient_material",
            "50move", "fifty_move_rule",
            "timevsinsufficient", "timeout_vs_insufficient_material");

    private ChessComGames() {
    }

    /**
     * Whether a game is worth storing: standard chess that actually started.
     * An aborted game's PGN claims a draw, so the result codes decide, not the PGN.
     */
    static boolean isImportable(ChessComGame game) {
        return "chess".equals(game.rules())
                && !"aborted".equals(game.white().result())
                && !"aborted".equals(game.black().result());
    }

    /** The game in the database's terms. */
    static NewGame toNewGame(ChessComGame game, List<PlayedMove> moves) {
        Outcome outcome = outcomeOf(game.white().result(), game.black().result());
        return new NewGame(
                game.uuid(), game.url(),
                player(game.white()), player(game.black()),
                game.white().rating(), game.black().rating(),
                outcome.result(), outcome.endedBy(),
                game.timeClass(), game.timeControl(), game.rated(), game.endedAt(),
                game.pgn(), moves);
    }

    static Outcome outcomeOf(String white, String black) {
        if ("win".equals(white) && DECISIVE_ENDINGS.containsKey(black)) {
            return new Outcome("1-0", DECISIVE_ENDINGS.get(black));
        }
        if ("win".equals(black) && DECISIVE_ENDINGS.containsKey(white)) {
            return new Outcome("0-1", DECISIVE_ENDINGS.get(white));
        }
        if (white.equals(black) && DRAWN_ENDINGS.containsKey(white)) {
            return new Outcome("1/2-1/2", DRAWN_ENDINGS.get(white));
        }
        throw new UnknownResultException(
                "Unknown result: White \"" + white + "\", Black \"" + black + "\"");
    }

    private static NewPlayer player(ChessComPlayer player) {
        return new NewPlayer(player.uuid(), player.username());
    }

    /** A game's result ("1-0") and how it ended ("resignation"). */
    record Outcome(String result, String endedBy) {
    }

    /** A result code these rules don't know: probably something new on Chess.com. */
    static class UnknownResultException extends RuntimeException {
        UnknownResultException(String message) {
            super(message);
        }
    }
}
