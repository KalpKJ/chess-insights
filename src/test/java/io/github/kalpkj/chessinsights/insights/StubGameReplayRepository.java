package io.github.kalpkj.chessinsights.insights;

import java.util.Optional;

/** A stub: answers with the game a test gives it, and remembers what it was asked. */
class StubGameReplayRepository implements GameReplayRepository {

    private Optional<Replay> replay = Optional.empty();
    long askedForGame;

    void willReturn(Optional<Replay> replay) {
        this.replay = replay;
    }

    @Override
    public Optional<Replay> replay(String username, long gameId) {
        askedForGame = gameId;
        return replay;
    }
}
