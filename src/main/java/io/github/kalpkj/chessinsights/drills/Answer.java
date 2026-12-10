package io.github.kalpkj.chessinsights.drills;

import io.github.kalpkj.chessinsights.analysis.AnalysedMove;
import io.github.kalpkj.chessinsights.analysis.Analysis;
import io.github.kalpkj.chessinsights.insights.UsualMove;

/**
 * A move played on a card, judged (#29): right if it's one of the engine's
 * top 3 moves and no more than {@link UsualMove#MISTAKE_CENTIPAWNS} below
 * its best, the same line that made the card.
 *
 * @param san   the move played, in SAN
 * @param yours what the engine said of it, or null if it never judged it
 * @param best  the engine's first choice
 * @param usual what the engine said of the player's usual move, or null
 */
public record Answer(String san, boolean right, AnalysedMove yours, AnalysedMove best, AnalysedMove usual) {

    static Answer judge(Analysis analysis, String uci, String san, String usualUci) {
        AnalysedMove best = analysis.moves().stream()
                .filter(move -> Integer.valueOf(1).equals(move.rank())).findFirst().orElseThrow();
        AnalysedMove yours = find(analysis, uci);
        boolean right = yours != null && yours.rank() != null
                && best.evaluation().asCentipawns() - yours.evaluation().asCentipawns() <= UsualMove.MISTAKE_CENTIPAWNS;
        return new Answer(san, right, yours, best, find(analysis, usualUci));
    }

    private static AnalysedMove find(Analysis analysis, String uci) {
        return analysis.moves().stream().filter(move -> move.uci().equals(uci)).findFirst().orElse(null);
    }
}
