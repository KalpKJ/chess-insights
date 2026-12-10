package io.github.kalpkj.chessinsights.analysis;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/** Keeps analyses in a map, with the same rules as the real table. */
class FakeAnalysisRepository implements AnalysisRepository {

    final Map<Long, Analysis> saved = new LinkedHashMap<>();

    @Override
    public void save(Analysis analysis) {
        saved.put(analysis.positionId(), analysis);
    }

    @Override
    public Optional<Analysis> find(long positionId) {
        return Optional.ofNullable(saved.get(positionId));
    }

    @Override
    public boolean needsAnalysis(long positionId, String usualUci) {
        Analysis analysis = saved.get(positionId);
        return analysis == null
                || usualUci != null && analysis.moves().stream().noneMatch(move -> move.uci().equals(usualUci));
    }
}
