package io.github.kalpkj.chessinsights.players;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * A stub: answers with the imported players a test gives it. Public because
 * the home page's tests use it too.
 */
public class StubImportedPlayerRepository implements ImportedPlayerRepository {

    private List<ImportedPlayer> players = List.of();

    public void willReturn(ImportedPlayer... players) {
        this.players = List.of(players);
    }

    @Override
    public List<ImportedPlayer> findAll() {
        return players;
    }

    @Override
    public Optional<ImportedPlayer> findByUsername(String username) {
        return players.stream().filter(p -> p.username().equalsIgnoreCase(username)).findFirst();
    }

    @Override
    public void recordImport(UUID chessComUuid, Instant at) {
        throw new UnsupportedOperationException("pages only read");
    }
}
