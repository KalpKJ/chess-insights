package io.github.kalpkj.chessinsights.importing;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import io.github.kalpkj.chessinsights.chesscom.ChessComPlayerNotFoundException;

/** Imports in the background, and their progress. Plain unit tests: no Spring, no threads. */
class ImportJobsTest {

    private static final ImportSummary SUMMARY = new ImportSummary(3, 1, 0, List.of());

    private final HoldingExecutor executor = new HoldingExecutor();

    @Test
    void startsTheImportInTheBackgroundAndKeepsItsSummary() {
        executor.hold();
        ImportJobs jobs = new ImportJobs((username, listener) -> SUMMARY, executor);

        assertThat(jobs.start("alice_test")).isTrue();
        assertThat(jobs.progress("alice_test").orElseThrow().status()).isEqualTo(ImportProgress.Status.RUNNING);

        executor.runAll();

        ImportProgress done = jobs.progress("alice_test").orElseThrow();
        assertThat(done.status()).isEqualTo(ImportProgress.Status.DONE);
        assertThat(done.summary()).isEqualTo(SUMMARY);
    }

    @Test
    void reportsTheMonthAndTheGamesWhileItRuns() {
        List<ImportProgress> seen = new ArrayList<>();
        ImportJobs[] jobs = new ImportJobs[1];
        jobs[0] = new ImportJobs((username, listener) -> {
            listener.monthStarted(YearMonth.of(2026, 9), 1, 2);
            listener.gameSaved(true);
            listener.monthStarted(YearMonth.of(2026, 10), 2, 2);
            listener.gameSaved(true);
            listener.gameSaved(false);
            seen.add(jobs[0].progress(username).orElseThrow());
            return SUMMARY;
        }, executor);

        jobs[0].start("alice_test");

        ImportProgress midway = seen.get(0);
        assertThat(midway.month()).isEqualTo(YearMonth.of(2026, 10));
        assertThat(midway.monthNumber()).isEqualTo(2);
        assertThat(midway.months()).isEqualTo(2);
        assertThat(midway.added()).isEqualTo(2);
        assertThat(midway.alreadyStored()).isEqualTo(1);
    }

    @Test
    void refusesASecondImportForThePlayerWhileOneRuns() {
        executor.hold();
        ImportJobs jobs = new ImportJobs((username, listener) -> SUMMARY, executor);

        assertThat(jobs.start("alice_test")).isTrue();
        assertThat(jobs.start("Alice_Test")).isFalse();  // the same player, any case

        assertThat(executor.waiting()).isEqualTo(1);
    }

    @Test
    void startsAgainOnceTheLastImportHasFinished() {
        ImportJobs jobs = new ImportJobs((username, listener) -> SUMMARY, executor);
        jobs.start("alice_test");

        assertThat(jobs.start("alice_test")).isTrue();
    }

    @Test
    void keepsWhatWentWrongWhenTheImportFails() {
        ChessComPlayerNotFoundException notFound = new ChessComPlayerNotFoundException("nobody_test");
        ImportJobs jobs = new ImportJobs((username, listener) -> {
            throw notFound;
        }, executor);

        jobs.start("nobody_test");

        ImportProgress failed = jobs.progress("nobody_test").orElseThrow();
        assertThat(failed.status()).isEqualTo(ImportProgress.Status.FAILED);
        assertThat(failed.error()).isSameAs(notFound);
    }

    @Test
    void findsAnImportWhateverTheCaseOfTheName() {
        ImportJobs jobs = new ImportJobs((username, listener) -> SUMMARY, executor);
        jobs.start("Alice_Test");

        assertThat(jobs.progress("alice_test")).isPresent();
    }

    @Test
    void knowsNothingOfAnImportNeverStarted() {
        ImportJobs jobs = new ImportJobs((username, listener) -> SUMMARY, executor);

        assertThat(jobs.progress("alice_test")).isEmpty();
    }
}
