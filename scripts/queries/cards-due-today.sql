-- The first imported player's drill cards due today (#30), most costly
-- first. Same SQL as JdbcScheduleRepository.due, with today written in.
SELECT id, box, due_on FROM drill_cards
WHERE player_id = (SELECT id FROM players WHERE id = (SELECT min(player_id) FROM imported_players))
  AND due_on <= current_date
ORDER BY cost DESC, id;
