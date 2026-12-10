package io.github.kalpkj.chessinsights.insights;

import java.util.List;

/** Every leak of every imported player, unfiltered, as on the leaks page. */
public interface LeakPositions {

    /** Most costly first. A position that is a leak for two players appears twice. */
    List<LeakPosition> everyLeak();
}
