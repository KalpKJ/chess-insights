package io.github.kalpkj.chessinsights.insights;

/**
 * Where a leak is, for anything that works on leaks without showing them
 * (the engine analysis, #80).
 *
 * @param usualUci the move most often played there, or null if every game
 *                 ended in the position
 */
public record LeakPosition(long positionId, String fen, String usualUci) {
}
