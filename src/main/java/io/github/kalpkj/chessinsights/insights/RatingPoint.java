package io.github.kalpkj.chessinsights.insights;

import java.time.LocalDate;

/** A player's rating in one time control at the end of one day: after their last game that day. */
public record RatingPoint(String timeClass, LocalDate day, int rating) {
}
