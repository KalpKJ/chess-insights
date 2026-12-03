-- An imported player's results by colour and time control (#19).
-- Same SQL as JdbcResultsRepository; the username is looked up from the first
-- imported player, so none is written into the repository.
SELECT pg.color,
       pg.time_class,
       count(*)                                  AS games,
       count(*) FILTER (WHERE pg.outcome = 'win')  AS wins,
       count(*) FILTER (WHERE pg.outcome = 'draw') AS draws,
       count(*) FILTER (WHERE pg.outcome = 'loss') AS losses
FROM player_games pg
JOIN imported_players ip ON ip.player_id = pg.player_id
JOIN players p           ON p.id = ip.player_id
WHERE lower(p.username) = (SELECT lower(username) FROM players
                           WHERE id = (SELECT min(player_id) FROM imported_players))
GROUP BY pg.color, pg.time_class
ORDER BY array_position(ARRAY['bullet', 'blitz', 'rapid', 'daily'], pg.time_class),
         pg.color DESC;
