-- A player's results per opening and colour (#20). Same SQL as
-- JdbcOpeningResultsRepository, with the first imported player written in,
-- so no username is in the repository.
WITH mine AS (
    SELECT pg.game_id, pg.color, pg.outcome
    FROM player_games pg
    JOIN imported_players ip ON ip.player_id = pg.player_id
    JOIN players p           ON p.id = ip.player_id
    WHERE lower(p.username) = (SELECT lower(username) FROM players
                               WHERE id = (SELECT min(player_id) FROM imported_players))
)
, deepest AS (
    SELECT DISTINCT ON (gm.game_id) gm.game_id, o.name
    FROM positions p
    JOIN openings o    ON o.id = p.opening_id
    JOIN moves m       ON m.to_position_id = p.id
    JOIN game_moves gm ON gm.move_id = m.id
    WHERE p.opening_id IS NOT NULL
    ORDER BY gm.game_id, gm.ply DESC
)
SELECT name, color, count(*) AS games,
       count(*) FILTER (WHERE outcome = 'win')  AS wins,
       count(*) FILTER (WHERE outcome = 'draw') AS draws,
       count(*) FILTER (WHERE outcome = 'loss') AS losses
FROM mine JOIN deepest USING (game_id)
GROUP BY name, color
ORDER BY name, color DESC;
