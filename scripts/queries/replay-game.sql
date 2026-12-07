-- One game to replay (#26): its moves in order, with the position after each.
-- Same SQL as JdbcGameReplayRepository.MOVES, for the first imported player's
-- most recent game.
SELECT gm.ply, m.san, m.uci, p.fen
FROM game_moves gm
JOIN moves m     ON m.id = gm.move_id
JOIN positions p ON p.id = m.to_position_id
WHERE gm.game_id = (SELECT pg.game_id FROM player_games pg
                    WHERE pg.player_id = (SELECT min(player_id) FROM imported_players)
                    ORDER BY pg.ended_at DESC LIMIT 1)
ORDER BY gm.ply;
