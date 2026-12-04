package io.github.kalpkj.chessinsights.players;

/**
 * A page was asked for about someone whose games were never imported.
 * {@link PlayerNotImportedHandler} turns it into the "not imported" page,
 * with status 404, for every controller at once.
 */
public class PlayerNotImportedException extends RuntimeException {

    private final String username;

    public PlayerNotImportedException(String username) {
        super(username + " hasn't been imported");
        this.username = username;
    }

    public String username() {
        return username;
    }
}
