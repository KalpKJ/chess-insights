package io.github.kalpkj.chessinsights.importing;

import java.util.List;

/**
 * What one import did.
 *
 * @param added         new games stored
 * @param alreadyStored games found that were stored by an earlier import
 * @param skipped       games deliberately left out: aborted games and chess variants
 * @param failures      games that couldn't be read or understood, and why
 */
public record ImportSummary(int added, int alreadyStored, int skipped, List<FailedGame> failures) {

    public ImportSummary {
        failures = List.copyOf(failures);
    }

    public int failed() {
        return failures.size();
    }

    /** One game that couldn't be imported. */
    public record FailedGame(String url, String reason) {
    }
}
