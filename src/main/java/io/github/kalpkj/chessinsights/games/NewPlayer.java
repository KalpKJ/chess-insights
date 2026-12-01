package io.github.kalpkj.chessinsights.games;

import java.util.UUID;

/** A player as Chess.com identifies them: a permanent id and the current username. */
public record NewPlayer(UUID chessComUuid, String username) {
}
