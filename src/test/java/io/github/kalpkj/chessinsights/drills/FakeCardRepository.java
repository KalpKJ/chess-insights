package io.github.kalpkj.chessinsights.drills;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** Cards kept in a list, for tests. Knows every player as "anyone". */
class FakeCardRepository implements CardRepository {

    final List<String> added = new ArrayList<>();
    final List<Double> costs = new ArrayList<>();
    private final List<DrillCard> cards = new ArrayList<>();

    @Override
    public boolean add(long playerId, String color, long positionId, double cost, Instant at) {
        costs.add(cost);
        String key = playerId + " " + color + " " + positionId;
        if (added.contains(key)) {
            return false;
        }
        added.add(key);
        cards.add(new DrillCard(cards.size() + 1, color, positionId, at));
        return true;
    }

    @Override
    public List<DrillCard> cardsOf(String username) {
        return List.copyOf(cards);
    }
}
