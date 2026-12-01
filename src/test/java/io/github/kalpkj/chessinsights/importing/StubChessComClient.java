package io.github.kalpkj.chessinsights.importing;

import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import io.github.kalpkj.chessinsights.chesscom.ChessComClient;
import io.github.kalpkj.chessinsights.chesscom.ChessComGame;
import io.github.kalpkj.chessinsights.chesscom.ChessComPlayerNotFoundException;

/**
 * A stub Chess.com for one player: answers with whatever games a test gives
 * it, month by month. No network.
 */
class StubChessComClient implements ChessComClient {

    private final String username;
    private final Map<YearMonth, List<ChessComGame>> months = new TreeMap<>();

    StubChessComClient(String username) {
        this.username = username;
    }

    StubChessComClient with(YearMonth month, ChessComGame... games) {
        months.computeIfAbsent(month, m -> new ArrayList<>()).addAll(List.of(games));
        return this;
    }

    @Override
    public List<YearMonth> archiveMonths(String requested) {
        checkPlayer(requested);
        return List.copyOf(months.keySet());
    }

    @Override
    public List<ChessComGame> games(String requested, YearMonth month) {
        checkPlayer(requested);
        return List.copyOf(months.getOrDefault(month, List.of()));
    }

    private void checkPlayer(String requested) {
        if (!requested.equalsIgnoreCase(username)) {
            throw new ChessComPlayerNotFoundException(requested);
        }
    }
}
