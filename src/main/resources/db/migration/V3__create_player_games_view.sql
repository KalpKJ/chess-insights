-- Every game seen from each player's side: one row for White, one for Black.
--
-- The games table stores a game once, with white_* and black_* columns.
-- Analysis asks questions about one player ("my results as Black"), which
-- against games would need a CASE for every column. This view does that
-- once, so every query after it can say WHERE player_id = ?.

CREATE VIEW player_games AS
SELECT g.id               AS game_id,
       g.white_player_id  AS player_id,
       'white'            AS color,
       g.white_rating     AS rating,
       g.black_player_id  AS opponent_id,
       g.black_rating     AS opponent_rating,
       CASE g.result WHEN '1-0' THEN 'win' WHEN '0-1' THEN 'loss' ELSE 'draw' END AS outcome,
       g.ended_by,
       g.time_class,
       g.time_control,
       g.rated,
       g.ended_at
FROM games g

UNION ALL

SELECT g.id,
       g.black_player_id,
       'black',
       g.black_rating,
       g.white_player_id,
       g.white_rating,
       CASE g.result WHEN '0-1' THEN 'win' WHEN '1-0' THEN 'loss' ELSE 'draw' END,
       g.ended_by,
       g.time_class,
       g.time_control,
       g.rated,
       g.ended_at
FROM games g;
