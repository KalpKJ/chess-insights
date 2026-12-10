package io.github.kalpkj.chessinsights.drills;

import java.time.LocalDate;

/** A card whose day has come, with the box it's in. */
public record DueCard(long id, int box, LocalDate dueOn) {
}
