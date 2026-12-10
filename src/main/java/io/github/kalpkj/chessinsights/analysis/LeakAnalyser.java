package io.github.kalpkj.chessinsights.analysis;

import java.time.Clock;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Executor;
import java.util.function.Supplier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import io.github.kalpkj.chessinsights.engine.Engine;
import io.github.kalpkj.chessinsights.engine.EngineException;
import io.github.kalpkj.chessinsights.engine.EngineMove;
import io.github.kalpkj.chessinsights.insights.LeakPosition;
import io.github.kalpkj.chessinsights.insights.LeakPositions;
import io.github.kalpkj.chessinsights.insights.PositionResultsRefreshed;

/**
 * Asks the engine about every leak that hasn't been analysed yet, and saves
 * what it says. Runs in the background, after each import's leaks are
 * refreshed and once when the app starts (to catch up on any it missed).
 * Each run ends by announcing {@link LeaksAnalysed}.
 */
@Component
class LeakAnalyser {

    /** Half-moves searched ahead: about 1.4 s a position for Stockfish 19 on a laptop. */
    static final int DEPTH = 18;
    /** How many of the engine's best moves to keep: a drill accepts any of them (#29). */
    static final int TOP_MOVES = 3;

    private static final Logger log = LoggerFactory.getLogger(LeakAnalyser.class);

    private final LeakPositions leaks;
    private final AnalysisRepository analyses;
    private final Supplier<Engine> engine;
    private final Executor executor;
    private final Clock clock;
    private final ApplicationEventPublisher events;

    @Autowired
    LeakAnalyser(LeakPositions leaks, AnalysisRepository analyses, ObjectProvider<Engine> engines,
            @Qualifier("analysisExecutor") Executor executor, Clock clock, ApplicationEventPublisher events) {
        // getIfAvailable: the engine if one is set up (stockfish.path), else null.
        this(leaks, analyses, engines::getIfAvailable, executor, clock, events);
    }

    LeakAnalyser(LeakPositions leaks, AnalysisRepository analyses, Supplier<Engine> engine, Executor executor,
            Clock clock, ApplicationEventPublisher events) {
        this.leaks = leaks;
        this.analyses = analyses;
        this.engine = engine;
        this.executor = executor;
        this.clock = clock;
        this.events = events;
    }

    @EventListener
    void positionResultsRefreshed(PositionResultsRefreshed event) {
        positionResultsRefreshed();
    }

    void positionResultsRefreshed() {
        executor.execute(this::analyseWaiting);
    }

    @EventListener(ApplicationReadyEvent.class)
    void appStarted() {
        executor.execute(this::analyseWaiting);
    }

    /**
     * Analyses every leak that needs it, most costly first, says how many it
     * did, and announces that it's done. Runs on one thread at a time (the
     * executor has one), so two runs never ask the engine at once.
     */
    int analyseWaiting() {
        int done = analyseWhatsWaiting();
        // Also after a run that analysed nothing: analyses saved earlier may
        // still have no cards (the first run after #29, say).
        events.publishEvent(new LeaksAnalysed());
        return done;
    }

    private int analyseWhatsWaiting() {
        List<LeakPosition> waiting = waiting();
        if (waiting.isEmpty()) {
            return 0;
        }
        Engine chess;
        try {
            chess = engine.get();
        } catch (RuntimeException e) {
            log.warn("Couldn't start the chess engine, so {} leaks wait unanalysed: {}", waiting.size(), e.getMessage());
            return 0;
        }
        if (chess == null) {
            log.info("{} leaks wait for analysis; set stockfish.path to analyse them", waiting.size());
            return 0;
        }
        log.info("Analysing {} leak positions with {}", waiting.size(), chess.name());
        int done = 0;
        for (LeakPosition leak : waiting) {
            try {
                analyses.save(analyse(chess, leak));
            } catch (EngineException e) {
                log.warn("Stopped after {} of {} leak positions: {}", done, waiting.size(), e.getMessage());
                return done;
            }
            done++;
            if (done % 10 == 0 || done == waiting.size()) {
                log.info("Analysed {} of {} leak positions; {} left", done, waiting.size(), waiting.size() - done);
            }
        }
        return done;
    }

    // Each position once, even when it's a leak for two players.
    private List<LeakPosition> waiting() {
        Set<Long> seen = new HashSet<>();
        List<LeakPosition> waiting = new ArrayList<>();
        for (LeakPosition leak : leaks.everyLeak()) {
            if (seen.add(leak.positionId()) && analyses.needsAnalysis(leak.positionId(), leak.usualUci())) {
                waiting.add(leak);
            }
        }
        return waiting;
    }

    private Analysis analyse(Engine chess, LeakPosition leak) {
        List<AnalysedMove> moves = new ArrayList<>();
        for (EngineMove best : chess.topMoves(leak.fen(), TOP_MOVES, DEPTH)) {
            moves.add(new AnalysedMove(best.uci(), Notation.san(leak.fen(), best.uci()), best.rank(), best.evaluation()));
        }
        String usual = leak.usualUci();
        if (usual != null && moves.stream().noneMatch(move -> move.uci().equals(usual))) {
            moves.add(new AnalysedMove(usual, Notation.san(leak.fen(), usual), null,
                    chess.evaluate(leak.fen(), usual, DEPTH)));
        }
        return new Analysis(leak.positionId(), chess.name(), DEPTH, clock.instant(), moves);
    }
}
