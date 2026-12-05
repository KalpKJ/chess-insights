package io.github.kalpkj.chessinsights.insights;

import java.util.List;
import java.util.Optional;

/** The opening tree: positions reached by lines of moves, and the moves played from them (#22). */
public interface OpeningTreeRepository {

    /**
     * Walks {@code moves} (in UCI, e.g. "e2e4") from the starting position.
     * Empty if some move was never played, in any stored game, from where the
     * walk had got to.
     */
    Optional<Line> line(List<String> moves);

    /**
     * The moves played from a position in the player's games with that colour
     * ("white" or "black"), most played first, then A to Z. Each game counts
     * once per move, even if it reached the position more than once.
     */
    List<TreeMove> movesFrom(String username, String color, long positionId, Filters filters);

    /** The same, with no filters. */
    default List<TreeMove> movesFrom(String username, String color, long positionId) {
        return movesFrom(username, color, positionId, Filters.NONE);
    }
}
