-- For each imported player, colour and position with that player to move:
-- how many of their games reached it, and the points they scored in them
-- (#23).
--
-- Leaks compare every position a player reaches with their overall score.
-- Working that out from game_moves reads ~93,000 rows per player and took
-- about 450 ms, every time the page was opened (see docs/performance.md). The
-- answer only changes when games are added, so it's worked out once and
-- saved: a MATERIALIZED VIEW is a query whose result PostgreSQL keeps as a
-- table. REFRESH MATERIALIZED VIEW runs the query again; the app does that
-- after an import adds games (PositionResultsRefresher).
--
-- "With the player to move": after Black's move (an even ply) for White,
-- after White's (an odd ply) for Black. DISTINCT counts a game once even if
-- it comes back to a position.

CREATE MATERIALIZED VIEW position_results AS
WITH visits AS (
    SELECT DISTINCT pg.player_id,
                    pg.color,
                    pg.game_id,
                    m.to_position_id AS position_id,
                    CASE pg.outcome WHEN 'win' THEN 1.0 WHEN 'draw' THEN 0.5 ELSE 0.0 END AS points
    FROM player_games pg
    JOIN imported_players ip ON ip.player_id = pg.player_id
    JOIN game_moves gm       ON gm.game_id = pg.game_id
    JOIN moves m             ON m.id = gm.move_id
    WHERE gm.ply % 2 = CASE pg.color WHEN 'white' THEN 0 ELSE 1 END
)
SELECT player_id, color, position_id, count(*) AS games, sum(points) AS points
FROM visits
GROUP BY player_id, color, position_id;

-- One row per player, colour and position. Being UNIQUE also lets the view
-- be refreshed CONCURRENTLY: pages keep reading the old rows meanwhile.
CREATE UNIQUE INDEX position_results_key ON position_results (player_id, color, position_id);

-- Statistics for the planner, which a new view doesn't have (see V14).
ANALYZE position_results;
