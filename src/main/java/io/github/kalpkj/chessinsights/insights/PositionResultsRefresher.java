package io.github.kalpkj.chessinsights.insights;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import io.github.kalpkj.chessinsights.importing.GamesImported;

/**
 * Keeps the position_results view (V15) up to date: it's a saved result, so
 * new games only show up in it once it's worked out again. Then it announces
 * that the leaks have changed.
 */
@Component
class PositionResultsRefresher {

    private final JdbcTemplate jdbc;
    private final ApplicationEventPublisher events;

    @Autowired
    PositionResultsRefresher(JdbcTemplate jdbc, ApplicationEventPublisher events) {
        this.jdbc = jdbc;
        this.events = events;
    }

    /** For tests that only need the refresh: it announces to no one. */
    PositionResultsRefresher(JdbcTemplate jdbc) {
        this(jdbc, event -> { });
    }

    /** Spring calls this when an import announces new games. */
    @EventListener
    void gamesImported(GamesImported event) {
        refresh();
        events.publishEvent(new PositionResultsRefreshed());
    }

    // CONCURRENTLY builds the new result beside the old one and swaps them, so
    // a page opened meanwhile reads the old rows instead of waiting. It's
    // slower (about 1.2 s against 0.4 s on 3,130 games) and needs the UNIQUE
    // index V15 creates.
    void refresh() {
        jdbc.execute("REFRESH MATERIALIZED VIEW CONCURRENTLY position_results");
    }
}
