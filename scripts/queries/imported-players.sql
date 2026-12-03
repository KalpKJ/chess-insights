-- The imported players with their games and latest game: the home page's
-- list and every player page (#54). Same SQL as JdbcImportedPlayerRepository.
SELECT p.username,
       count(pg.game_id) AS games,
       max(pg.ended_at)  AS latest_ended_at,
       ip.first_imported_at,
       ip.last_imported_at
FROM imported_players ip
JOIN players p             ON p.id = ip.player_id
LEFT JOIN player_games pg  ON pg.player_id = ip.player_id
GROUP BY p.id, p.username, ip.first_imported_at, ip.last_imported_at
ORDER BY lower(p.username);
