package io.github.kalpkj.chessinsights.drills;

import java.time.Clock;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import io.github.kalpkj.chessinsights.analysis.LeaksAnalysed;
import io.github.kalpkj.chessinsights.insights.LeakPosition;
import io.github.kalpkj.chessinsights.insights.LeakPositions;

/**
 * Makes a drill card for every leak where the player's usual move is a
 * mistake by the engine's measure. A leak whose usual move is fine, or that
 * hasn't been analysed yet, gets none. Cards are never removed here: a card
 * whose leak goes away keeps its history.
 */
@Component
class CardMaker {

    private static final Logger log = LoggerFactory.getLogger(CardMaker.class);

    private final LeakPositions leaks;
    private final CardRepository cards;
    private final Clock clock;

    CardMaker(LeakPositions leaks, CardRepository cards, Clock clock) {
        this.leaks = leaks;
        this.cards = cards;
        this.clock = clock;
    }

    /** Runs on the analyser's thread, straight after it announces it's done. */
    @EventListener
    void leaksAnalysed(LeaksAnalysed event) {
        int made = makeCards();
        if (made > 0) {
            log.info("Made {} new drill cards", made);
        }
    }

    /** Adds the cards that are missing, and says how many. */
    int makeCards() {
        int made = 0;
        for (LeakPosition leak : leaks.everyLeak()) {
            if (leak.usualMoveIsMistake()
                    && cards.add(leak.playerId(), leak.color(), leak.positionId(), leak.cost(), clock.instant())) {
                made++;
            }
        }
        return made;
    }
}
