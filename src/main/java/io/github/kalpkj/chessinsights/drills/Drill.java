package io.github.kalpkj.chessinsights.drills;

import io.github.kalpkj.chessinsights.insights.Line;

/**
 * A card, with what its page shows.
 *
 * @param color the player's colour, who is to move
 * @param line  the position, its opening, and the moves of the newest game that reached it
 * @param usual the player's usual move there, or null if every game ended there
 */
public record Drill(long id, String color, Line line, UsualResult usual) {
}
