package io.github.kalpkj.chessinsights.drills;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** A stub: knows the drills a test gives it, for any player. */
class StubDrillRepository implements DrillRepository {

    private final List<Drill> drills = new ArrayList<>();

    void willReturn(Drill... given) {
        drills.clear();
        drills.addAll(List.of(given));
    }

    @Override
    public List<Drill> drillsOf(String username) {
        return List.copyOf(drills);
    }

    @Override
    public Optional<Drill> drill(String username, long id) {
        return drills.stream().filter(d -> d.id() == id).findFirst();
    }
}
