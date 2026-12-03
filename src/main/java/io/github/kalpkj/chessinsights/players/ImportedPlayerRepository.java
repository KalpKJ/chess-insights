package io.github.kalpkj.chessinsights.players;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Remembers whose games were imported. */
public interface ImportedPlayerRepository {

    /**
     * Records that this player was imported now: the first time, or again.
     * Does nothing if the player isn't stored, which happens when they had
     * no games to store.
     */
    void recordImport(UUID chessComUuid, Instant at);

    /** Every imported player, by name. */
    List<ImportedPlayer> findAll();

    /** The imported player with this username, in any case; empty if they were never imported. */
    Optional<ImportedPlayer> findByUsername(String username);
}
