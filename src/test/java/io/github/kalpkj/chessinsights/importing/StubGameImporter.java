package io.github.kalpkj.chessinsights.importing;

import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

/**
 * A stub import: answers with a summary the test chooses, or throws the
 * exception the test chooses, and remembers which usernames it was asked for.
 * No Chess.com, no database.
 */
class StubGameImporter implements GameImporter {

    private final List<String> usernames = new ArrayList<>();
    private ImportSummary summary;
    private RuntimeException failure;
    private Runnable whileRunning = () -> { };

    void willReturn(ImportSummary summary) {
        this.summary = summary;
        this.failure = null;
    }

    void willThrow(RuntimeException failure) {
        this.failure = failure;
        this.summary = null;
    }

    /**
     * Something to do half-way through the import, after reporting October
     * 2026 (month 3 of 4) with 2 games added and 1 already stored: a test
     * looks at the page then, while the import is still running.
     */
    void whileRunning(Runnable check) {
        this.whileRunning = check;
    }

    /** Forgets everything, so each test starts clean. */
    void reset() {
        usernames.clear();
        whileRunning = () -> { };
        willReturn(new ImportSummary(0, 0, 0, List.of()));
    }

    List<String> usernames() {
        return List.copyOf(usernames);
    }

    @Override
    public ImportSummary importGames(String username, ImportListener listener) {
        usernames.add(username);
        if (failure != null) {
            throw failure;
        }
        listener.monthStarted(YearMonth.of(2026, 10), 3, 4);
        listener.gameSaved(true);
        listener.gameSaved(true);
        listener.gameSaved(false);
        whileRunning.run();
        return summary;
    }
}
