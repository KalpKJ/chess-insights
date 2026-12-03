package io.github.kalpkj.chessinsights.importing;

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

    void willReturn(ImportSummary summary) {
        this.summary = summary;
        this.failure = null;
    }

    void willThrow(RuntimeException failure) {
        this.failure = failure;
        this.summary = null;
    }

    /** Forgets everything, so each test starts clean. */
    void reset() {
        usernames.clear();
        willReturn(new ImportSummary(0, 0, 0, List.of()));
    }

    List<String> usernames() {
        return List.copyOf(usernames);
    }

    @Override
    public ImportSummary importGames(String username) {
        usernames.add(username);
        if (failure != null) {
            throw failure;
        }
        return summary;
    }
}
