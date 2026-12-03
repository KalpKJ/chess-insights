package io.github.kalpkj.chessinsights.insights;

import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import io.github.kalpkj.chessinsights.importing.GamesImported;

/**
 * The import and the refresher never mention each other: Spring delivers the
 * import's announcement. This checks that delivery in the whole running app,
 * with a spy (the real refresher, watched) in place of the refresher.
 */
@SpringBootTest
@ActiveProfiles("test")
class PositionResultsRefreshWiringTest {

    @Autowired
    private ApplicationEventPublisher events;

    @MockitoSpyBean
    private PositionResultsRefresher refresher;

    @Test
    void refreshesWhenAnImportAnnouncesNewGames() {
        GamesImported imported = new GamesImported("alice_test", 3);

        events.publishEvent(imported);

        verify(refresher).gamesImported(imported);
    }
}
