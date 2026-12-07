-- position_results (V15) again, with a time control on each row (#27), so
-- leaks can be filtered by time control without working them out live.
--
-- GROUPING SETS asks for two groupings in one pass over the games:
--   (player, colour, time control, position): one row per time control;
--   (player, colour, position): one row across them all, its time control
--   left NULL by GROUP BY, written as 'any'.
-- So a page without a time-control filter reads the 'any' rows, and one with
-- a filter reads that time control's rows: either way, no adding up at page
-- time. Dates aren't kept here: a range of days would need every game's own
-- row, which is the work the view exists to save (V15).
--
-- A materialized view's query can't be changed in place, so it's dropped and
-- made again; it holds no data of its own, only a saved result.

DROP MATERIALIZED VIEW position_results;

CREATE MATERIALIZED VIEW position_results AS
WITH visits AS (
    SELECT DISTINCT pg.player_id,
                    pg.color,
                    pg.time_class,
                    pg.game_id,
                    m.to_position_id AS position_id,
                    CASE pg.outcome WHEN 'win' THEN 1.0 WHEN 'draw' THEN 0.5 ELSE 0.0 END AS points
    FROM player_games pg
    JOIN imported_players ip ON ip.player_id = pg.player_id
    JOIN game_moves gm       ON gm.game_id = pg.game_id
    JOIN moves m             ON m.id = gm.move_id
    WHERE gm.ply % 2 = CASE pg.color WHEN 'white' THEN 0 ELSE 1 END
)
SELECT player_id,
       color,
       COALESCE(time_class, 'any') AS time_class,
       position_id,
       count(*) AS games,
       sum(points) AS points
FROM visits
GROUP BY GROUPING SETS ((player_id, color, time_class, position_id),
                        (player_id, color, position_id));

-- One row per player, colour, time control and position; being UNIQUE also
-- lets the view be refreshed CONCURRENTLY (V15).
CREATE UNIQUE INDEX position_results_key ON position_results (player_id, color, time_class, position_id);

-- Leaks want the few hundred positions reached in at least 5 games, out of
-- about 161,000 rows: this index finds them by range on games (2-6 ms
-- instead of about 50 ms reading every row; see docs/performance.md).
CREATE INDEX position_results_by_games ON position_results (player_id, time_class, games);

-- Statistics for the planner, which a new view doesn't have (CONTRIBUTING.md).
ANALYZE position_results;
