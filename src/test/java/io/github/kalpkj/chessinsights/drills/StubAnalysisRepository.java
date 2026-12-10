package io.github.kalpkj.chessinsights.drills;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import io.github.kalpkj.chessinsights.analysis.Analysis;
import io.github.kalpkj.chessinsights.analysis.AnalysisRepository;

/** A stub: knows the analyses a test gives it. */
class StubAnalysisRepository implements AnalysisRepository {

    private final Map<Long, Analysis> analyses = new HashMap<>();

    void willReturn(Analysis analysis) {
        analyses.put(analysis.positionId(), analysis);
    }

    @Override
    public void save(Analysis analysis) {
        throw new UnsupportedOperationException("pages only read analyses");
    }

    @Override
    public Optional<Analysis> find(long positionId) {
        return Optional.ofNullable(analyses.get(positionId));
    }

    @Override
    public boolean needsAnalysis(long positionId, String usualUci) {
        throw new UnsupportedOperationException("pages only read analyses");
    }
}
