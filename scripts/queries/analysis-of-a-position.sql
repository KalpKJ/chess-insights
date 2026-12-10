-- One saved analysis (#80): the engine's moves for the most costly leak's
-- position, as JdbcAnalysisRepository.find reads them.
SELECT uci, san, rank, centipawns, mate
FROM analysed_moves
WHERE position_id = (SELECT position_id FROM position_analyses ORDER BY analysed_at LIMIT 1)
ORDER BY rank NULLS LAST, uci;
