package io.github.kalpkj.chessinsights.importing;

/**
 * Imports a player's Chess.com games. The import page depends on this
 * interface, not on {@link GameImportService}, so its tests can use a stub.
 */
public interface GameImporter {

    /**
     * Imports every game of the player, telling {@code listener} how it's
     * going, month by month and game by game.
     *
     * @throws io.github.kalpkj.chessinsights.chesscom.ChessComPlayerNotFoundException if there's no such player
     * @throws io.github.kalpkj.chessinsights.chesscom.ChessComUnavailableException if Chess.com can't be reached
     */
    ImportSummary importGames(String username, ImportListener listener);

    /** The same, with nobody listening. */
    default ImportSummary importGames(String username) {
        return importGames(username, ImportListener.NONE);
    }
}
