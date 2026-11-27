package io.github.kalpkj.chessinsights.home;

import java.time.OffsetDateTime;

/** What the home page shows about the database. */
public record DatabaseInfo(String name, String version, OffsetDateTime checkedAt) {
}
