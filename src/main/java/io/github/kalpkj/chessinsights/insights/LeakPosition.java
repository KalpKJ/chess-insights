package io.github.kalpkj.chessinsights.insights;

/**
 * Where a leak is, for anything that works on leaks without showing them
 * (the engine analysis, #80, and the drill cards, #29).
 *
 * @param color     the colour the player had there
 * @param usualUci  the move most often played there, or null if every game
 *                  ended in the position
 * @param usualLoss what the usual move gives up against the engine's best,
 *                  in centipawns, or null if it hasn't been judged yet
 */
public record LeakPosition(long playerId, String color, long positionId, String fen, String usualUci,
        Integer usualLoss) {

    /** True if the usual move is a mistake by the rule of {@link UsualMove#mistake()}. */
    public boolean usualMoveIsMistake() {
        return usualUci != null && UsualMove.isMistake(usualLoss);
    }
}
