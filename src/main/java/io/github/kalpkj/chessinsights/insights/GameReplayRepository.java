package io.github.kalpkj.chessinsights.insights;

import java.util.Optional;

/** One game to replay (#26). */
public interface GameReplayRepository {

    /** The game with its moves, if the imported player played it; empty otherwise. */
    Optional<Replay> replay(String username, long gameId);
}
