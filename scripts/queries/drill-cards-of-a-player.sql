-- A player's drill cards (#29), oldest first, as JdbcCardRepository.cardsOf
-- reads them, for the first imported player.
SELECT c.id, c.color, c.position_id, c.created_at
FROM drill_cards c
JOIN players p ON p.id = c.player_id
WHERE lower(p.username) = lower((SELECT username FROM players WHERE id = (SELECT min(player_id) FROM imported_players)))
ORDER BY c.created_at, c.id;
