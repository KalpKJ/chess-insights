package io.github.kalpkj.chessinsights.games;

/** Stores games, with their players, positions and moves. */
public interface GameRepository {

    /**
     * Saves one game with everything it needs: both players, every position,
     * every move and the game's list of moves. All of it is saved, or none
     * of it.
     *
     * Positions and moves that earlier games already stored are reused, and a
     * player's username is updated if it changed.
     *
     * @return true if the game was saved; false if it was already stored, in
     *         which case nothing changes
     */
    boolean save(NewGame game);
}
