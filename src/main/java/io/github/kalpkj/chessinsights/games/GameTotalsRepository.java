package io.github.kalpkj.chessinsights.games;

/** Reads totals about the stored games. */
public interface GameTotalsRepository {

    GameTotals fetch();
}
