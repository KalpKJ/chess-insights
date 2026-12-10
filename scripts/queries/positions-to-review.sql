-- The positions of a game Stockfish hasn't evaluated yet (#29 follow-up).
-- Same SQL as JdbcGameReviews.WAITING, for the first imported player's
-- second most recent game (the most recent is reviewed already).
SELECT position_id, fen FROM (
    SELECT DISTINCT ON (gp.position_id) gp.position_id, p.fen, gp.ply
    FROM (
        SELECT m.from_position_id AS position_id, 0 AS ply
        FROM game_moves gm JOIN moves m ON m.id = gm.move_id
        WHERE gm.game_id = (SELECT pg.game_id FROM player_games pg WHERE pg.player_id = (SELECT min(player_id) FROM imported_players) ORDER BY pg.ended_at DESC OFFSET 1 LIMIT 1) AND gm.ply = 1
        UNION ALL
        SELECT m.to_position_id, gm.ply
        FROM game_moves gm JOIN moves m ON m.id = gm.move_id
        WHERE gm.game_id = (SELECT pg.game_id FROM player_games pg WHERE pg.player_id = (SELECT min(player_id) FROM imported_players) ORDER BY pg.ended_at DESC OFFSET 1 LIMIT 1)
    ) gp
    JOIN positions p ON p.id = gp.position_id
    LEFT JOIN position_evaluations e ON e.position_id = gp.position_id
    WHERE e.position_id IS NULL
    ORDER BY gp.position_id, gp.ply
) waiting
ORDER BY ply;
