package io.github.kalpkj.chessinsights.importing;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import io.github.kalpkj.chessinsights.players.ImportedPlayer;
import io.github.kalpkj.chessinsights.players.ImportedPlayerRepository;

/**
 * A fake: remembers each recorded import in a map, keeping the first time
 * and moving the last, like the real table. The import service only records,
 * so the reading methods aren't needed here.
 */
class FakeImportedPlayerRepository implements ImportedPlayerRepository {

    /** Chess.com id → [first import, last import]. */
    private final Map<UUID, Instant[]> imports = new LinkedHashMap<>();

    @Override
    public void recordImport(UUID chessComUuid, Instant at) {
        imports.merge(chessComUuid, new Instant[] {at, at}, (old, now) -> new Instant[] {old[0], at});
    }

    Map<UUID, Instant[]> imports() {
        return Map.copyOf(imports);
    }

    @Override
    public List<ImportedPlayer> findAll() {
        throw new UnsupportedOperationException("not used by the import");
    }

    @Override
    public Optional<ImportedPlayer> findByUsername(String username) {
        throw new UnsupportedOperationException("not used by the import");
    }
}
