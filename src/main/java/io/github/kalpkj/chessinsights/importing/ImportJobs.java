package io.github.kalpkj.chessinsights.importing;

import java.time.YearMonth;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

/**
 * Runs imports in the background and remembers how each is going (#52).
 *
 * The page's request starts an import and answers at once; the import itself
 * runs on another thread (the {@link Executor}). Progress is kept in memory,
 * one entry per player: enough for one person on one server. If the app
 * restarts, the entries are gone, and the page says there's no import running.
 */
@Component
public class ImportJobs {

    private final GameImporter importer;
    private final Executor background;

    // Several threads use this map at once: the import's, and every request
    // asking for progress. ConcurrentHashMap is safe for that; a HashMap isn't.
    private final Map<String, ImportProgress> progress = new ConcurrentHashMap<>();

    public ImportJobs(GameImporter importer, @Qualifier("importExecutor") Executor background) {
        this.importer = importer;
        this.background = background;
    }

    /**
     * Starts importing the player's games in the background. False, and
     * nothing started, if an import for that player is already running.
     */
    public boolean start(String username) {
        String key = keyOf(username);
        // synchronized: two clicks at the same moment mustn't both start one.
        synchronized (this) {
            ImportProgress current = progress.get(key);
            if (current != null && current.running()) {
                return false;
            }
            progress.put(key, ImportProgress.started(username));
        }
        background.execute(() -> run(username, key));
        return true;
    }

    /** How the player's latest import is going, or empty if none was started since the app started. */
    public Optional<ImportProgress> progress(String username) {
        return Optional.ofNullable(progress.get(keyOf(username)));
    }

    private void run(String username, String key) {
        ImportListener listener = new ImportListener() {
            @Override
            public void monthStarted(YearMonth month, int number, int of) {
                progress.computeIfPresent(key, (k, p) -> p.inMonth(month, number, of));
            }

            @Override
            public void gameSaved(boolean added) {
                progress.computeIfPresent(key, (k, p) -> p.withGame(added));
            }
        };
        try {
            ImportSummary summary = importer.importGames(username, listener);
            progress.computeIfPresent(key, (k, p) -> p.done(summary));
        } catch (RuntimeException e) {
            // On a background thread nobody else would see this: keep it for the page.
            progress.computeIfPresent(key, (k, p) -> p.failed(e));
        }
    }

    /** One entry per player, whatever case their name was typed in. */
    private static String keyOf(String username) {
        return username.toLowerCase(Locale.ROOT);
    }
}
