package io.github.kalpkj.chessinsights.analysis;

import java.util.List;

import io.github.kalpkj.chessinsights.engine.EngineMove;

/** Saved position evaluations (V20), for reviewing games. */
public interface GameReviews {

    /** The game's positions with no evaluation yet, from the start, each once. */
    List<PositionToReview> waiting(long gameId);

    /**
     * Saves the engine's best move in a position, or, with a null move, that
     * the position has no moves. A position already saved is left as it was.
     */
    void save(long positionId, String engineName, int depth, EngineMove best, String bestSan);
}
