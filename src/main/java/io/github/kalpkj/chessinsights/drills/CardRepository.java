package io.github.kalpkj.chessinsights.drills;

import java.time.Instant;
import java.util.List;

/** Saved drill cards (V19). */
public interface CardRepository {

    /**
     * Adds a card for the player's leak, unless they already have one for it;
     * either way the card takes the leak's latest cost.
     *
     * @return true if the card is new
     */
    boolean add(long playerId, String color, long positionId, double cost, Instant at);

    /** A player's cards, oldest first. None for an unknown player. */
    List<DrillCard> cardsOf(String username);
}
