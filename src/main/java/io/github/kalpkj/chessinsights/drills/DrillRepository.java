package io.github.kalpkj.chessinsights.drills;

import java.util.List;
import java.util.Optional;

/** Cards with what their pages show (V19, and the games behind them). */
public interface DrillRepository {

    /** A player's cards, oldest first. */
    List<Drill> drillsOf(String username);

    /** One of the player's cards; empty if it isn't theirs or doesn't exist. */
    Optional<Drill> drill(String username, long id);
}
