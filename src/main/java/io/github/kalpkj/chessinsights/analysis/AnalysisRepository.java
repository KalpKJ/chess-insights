package io.github.kalpkj.chessinsights.analysis;

import java.util.Optional;

/** Saved engine analyses (V17). */
public interface AnalysisRepository {

    /** Saves it, replacing any earlier analysis of the same position. */
    void save(Analysis analysis);

    Optional<Analysis> find(long positionId);

    /**
     * True if the position has no analysis, or has one without an evaluation
     * of {@code usualUci} (the usual move can change after an import). A null
     * usual move needs nothing more.
     */
    boolean needsAnalysis(long positionId, String usualUci);
}
