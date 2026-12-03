package io.github.kalpkj.chessinsights.insights;

import java.time.LocalDate;

/** A player's highest rating in one time control, after any game, and the first day they reached it. */
public record BestRating(String timeClass, int rating, LocalDate day) {
}
