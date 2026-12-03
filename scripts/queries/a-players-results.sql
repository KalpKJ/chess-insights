-- One player's wins, draws and losses: the shape of every insight (#19).
-- "The player with the most games" stands in for an imported player, so no
-- username is written into the repository.
SELECT outcome, count(*)
FROM player_games
WHERE player_id = (SELECT player_id FROM player_games GROUP BY player_id ORDER BY count(*) DESC LIMIT 1)
GROUP BY outcome;
