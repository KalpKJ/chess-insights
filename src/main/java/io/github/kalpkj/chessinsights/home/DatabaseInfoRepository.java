package io.github.kalpkj.chessinsights.home;

/**
 * Where the home page gets its facts about the database.
 *
 * The controller depends on this interface, not on a class that runs SQL.
 * That keeps the controller about web pages only, and lets a test hand it a
 * fake repository without a real database.
 */
public interface DatabaseInfoRepository {

    DatabaseInfo fetch();
}
