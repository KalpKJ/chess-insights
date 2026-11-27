package io.github.kalpkj.chessinsights.home;

/**
 * A stub: a stand-in repository that returns whatever answer the test gives
 * it, with no database behind it.
 *
 * It's a stub rather than a fake because it has no working logic of its own;
 * it only hands back a canned answer. (A fake would actually work, just in a
 * simpler way, like an in-memory list instead of a table.)
 */
class StubDatabaseInfoRepository implements DatabaseInfoRepository {

    private final DatabaseInfo answer;

    StubDatabaseInfoRepository(DatabaseInfo answer) {
        this.answer = answer;
    }

    @Override
    public DatabaseInfo fetch() {
        return answer;
    }
}
