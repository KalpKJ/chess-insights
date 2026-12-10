package io.github.kalpkj.chessinsights.drills;

import java.time.Instant;

/**
 * A position to practise: one of a player's leaks where their usual move is
 * a mistake (#29).
 *
 * @param color the colour the player has there, which is also the side to move
 */
public record DrillCard(long id, String color, long positionId, Instant createdAt) {
}
