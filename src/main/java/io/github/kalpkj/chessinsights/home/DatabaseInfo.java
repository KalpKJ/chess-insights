package io.github.kalpkj.chessinsights.home;

import java.time.LocalDateTime;

/** What the home page shows about the database. */
public record DatabaseInfo(String name, String version, LocalDateTime checkedAt) {
}
