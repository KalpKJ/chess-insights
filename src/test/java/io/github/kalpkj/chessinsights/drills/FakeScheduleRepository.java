package io.github.kalpkj.chessinsights.drills;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import io.github.kalpkj.chessinsights.insights.Streak;

/** Cards and answers in memory, for one player, with the same rules as the tables. */
class FakeScheduleRepository implements ScheduleRepository {

    /** One card's schedule: box and due are null until it's introduced. */
    static final class Card {
        final long id;
        final double cost;
        Integer box;
        LocalDate due;
        LocalDate introduced;

        Card(long id, double cost) {
            this.id = id;
            this.cost = cost;
        }
    }

    final Map<Long, Card> cards = new LinkedHashMap<>();
    final List<String> answers = new ArrayList<>();
    Streak streak = new Streak(0, 0);
    String streakAsked;

    FakeScheduleRepository card(long id, double cost, Integer box, LocalDate due) {
        Card card = new Card(id, cost);
        card.box = box;
        card.due = due;
        cards.put(id, card);
        return this;
    }

    @Override
    public Integer box(long cardId) {
        Card card = cards.get(cardId);
        return card == null ? null : card.box;
    }

    @Override
    public void saveAnswer(long cardId, String uci, boolean right, Instant at, int box, LocalDate due) {
        answers.add(cardId + " " + uci + " " + (right ? "right" : "wrong") + " " + at);
        Card card = cards.get(cardId);
        card.box = box;
        card.due = due;
    }

    @Override
    public int introducedOn(String username, LocalDate day) {
        return (int) cards.values().stream().filter(c -> day.equals(c.introduced)).count();
    }

    @Override
    public int introduce(String username, LocalDate day, int count) {
        List<Card> fresh = cards.values().stream().filter(c -> c.box == null)
                .sorted(Comparator.comparingDouble((Card c) -> -c.cost)).limit(count).toList();
        fresh.forEach(c -> {
            c.box = 1;
            c.due = day;
            c.introduced = day;
        });
        return fresh.size();
    }

    @Override
    public List<DueCard> due(String username, LocalDate day) {
        return cards.values().stream().filter(c -> c.due != null && !c.due.isAfter(day))
                .sorted(Comparator.comparingDouble((Card c) -> -c.cost))
                .map(c -> new DueCard(c.id, c.box, c.due)).toList();
    }

    @Override
    public Streak streak(String username, LocalDate today, ZoneId zone) {
        streakAsked = username + " " + today + " " + zone;
        return streak;
    }
}
