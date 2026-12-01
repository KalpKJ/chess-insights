package io.github.kalpkj.chessinsights.importing;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import io.github.kalpkj.chessinsights.games.GameRepository;
import io.github.kalpkj.chessinsights.games.NewGame;

/**
 * A fake: a GameRepository that really works, but keeps games in a map
 * instead of a database. Like the real one, it stores each game once.
 */
class FakeGameRepository implements GameRepository {

    private final Map<UUID, NewGame> games = new LinkedHashMap<>();

    @Override
    public boolean save(NewGame game) {
        return games.putIfAbsent(game.chessComUuid(), game) == null;
    }

    List<NewGame> saved() {
        return List.copyOf(games.values());
    }

    NewGame saved(UUID chessComUuid) {
        return games.get(chessComUuid);
    }
}
