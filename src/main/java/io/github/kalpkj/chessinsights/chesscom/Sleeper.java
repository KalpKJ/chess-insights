package io.github.kalpkj.chessinsights.chesscom;

import java.time.Duration;

/**
 * Waits. An interface so tests can pass in a spy that records the wait
 * instead of actually waiting.
 */
interface Sleeper {

    void sleep(Duration duration);
}
