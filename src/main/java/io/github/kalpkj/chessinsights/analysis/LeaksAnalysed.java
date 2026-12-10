package io.github.kalpkj.chessinsights.analysis;

/**
 * Announced each time the analyser has been through the leaks, whether or
 * not it analysed any: whatever needs the engine's judgement (the drill
 * cards, #29) can catch up.
 */
public record LeaksAnalysed() {
}
