package io.github.kalpkj.chessinsights.chesscom;

import java.time.Duration;

import org.springframework.stereotype.Component;

/** The real Sleeper: pauses the current thread. */
@Component
class ThreadSleeper implements Sleeper {

    @Override
    public void sleep(Duration duration) {
        try {
            Thread.sleep(duration);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ChessComUnavailableException("Interrupted while waiting to call Chess.com again", e);
        }
    }
}
