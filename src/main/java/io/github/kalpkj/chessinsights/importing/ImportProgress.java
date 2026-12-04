package io.github.kalpkj.chessinsights.importing;

import java.time.YearMonth;

/**
 * How far one player's import has got. A record never changes: each step
 * makes a new one, so whoever reads it (the page, on another thread) always
 * sees a whole, consistent picture.
 *
 * @param month       the month being read, or null before the first
 * @param monthNumber which month that is, counting from 1
 * @param months      how many months there are
 * @param summary     what happened, once {@link Status#DONE}; null before
 * @param error       what went wrong, once {@link Status#FAILED}; null otherwise
 */
public record ImportProgress(String username, Status status, YearMonth month, int monthNumber, int months,
        int added, int alreadyStored, ImportSummary summary, RuntimeException error) {

    public enum Status { RUNNING, DONE, FAILED }

    static ImportProgress started(String username) {
        return new ImportProgress(username, Status.RUNNING, null, 0, 0, 0, 0, null, null);
    }

    ImportProgress inMonth(YearMonth month, int number, int of) {
        return new ImportProgress(username, status, month, number, of, added, alreadyStored, summary, error);
    }

    ImportProgress withGame(boolean wasAdded) {
        return new ImportProgress(username, status, month, monthNumber, months,
                added + (wasAdded ? 1 : 0), alreadyStored + (wasAdded ? 0 : 1), summary, error);
    }

    ImportProgress done(ImportSummary summary) {
        return new ImportProgress(username, Status.DONE, month, monthNumber, months, added, alreadyStored, summary, null);
    }

    ImportProgress failed(RuntimeException error) {
        return new ImportProgress(username, Status.FAILED, month, monthNumber, months, added, alreadyStored, null, error);
    }

    public boolean running() {
        return status == Status.RUNNING;
    }
}
