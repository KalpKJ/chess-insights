-- One game to replay (#26): its moves in order, with the position after each
-- and, once reviewed (#29 follow-up, V20), Stockfish's evaluations of the
-- positions before and after. Same SQL as JdbcGameReplayRepository.MOVES,
-- for the first imported player's most recent game.
SELECT gm.ply, m.san, m.uci, p.fen,
       CASE WHEN before.best_uci IS NOT NULL
            THEN move_score(before.centipawns, before.mate) END AS before,
       CASE WHEN after.position_id IS NULL THEN NULL
            WHEN after.best_uci IS NULL THEN CASE WHEN m.san LIKE '%#' THEN -100000 ELSE 0 END
            ELSE move_score(after.centipawns, after.mate) END AS after,
       before.best_san, before.best_uci
FROM game_moves gm
JOIN moves m     ON m.id = gm.move_id
JOIN positions p ON p.id = m.to_position_id
LEFT JOIN position_evaluations before ON before.position_id = m.from_position_id
LEFT JOIN position_evaluations after  ON after.position_id = m.to_position_id
WHERE gm.game_id = (SELECT pg.game_id FROM player_games pg
                    WHERE pg.player_id = (SELECT min(player_id) FROM imported_players)
                    ORDER BY pg.ended_at DESC LIMIT 1)
ORDER BY gm.ply;
