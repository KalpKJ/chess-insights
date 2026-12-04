package io.github.kalpkj.chessinsights.importing;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.Executor;

/**
 * Runs "background" work when the test says, on the test's own thread. By
 * default it runs each task at once; after hold(), tasks wait until
 * runAll(). No real threads, so no test ever waits on a clock.
 */
class HoldingExecutor implements Executor {

    private final Deque<Runnable> waiting = new ArrayDeque<>();
    private boolean holding;

    @Override
    public void execute(Runnable task) {
        if (holding) {
            waiting.add(task);
        } else {
            task.run();
        }
    }

    void hold() {
        holding = true;
    }

    /** Runs every waiting task, and stops holding. */
    void runAll() {
        holding = false;
        while (!waiting.isEmpty()) {
            waiting.poll().run();
        }
    }

    int waiting() {
        return waiting.size();
    }

    void reset() {
        waiting.clear();
        holding = false;
    }
}
