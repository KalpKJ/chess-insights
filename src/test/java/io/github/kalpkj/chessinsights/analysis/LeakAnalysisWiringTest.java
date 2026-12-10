package io.github.kalpkj.chessinsights.analysis;

import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import io.github.kalpkj.chessinsights.importing.GamesImported;

/**
 * An import announces new games; the summary is refreshed; the refresher
 * announces that; the analyser hears it. Checked in the whole running app.
 * The test profile has no engine, so the analyser hears it and does nothing.
 */
@SpringBootTest
@ActiveProfiles("test")
class LeakAnalysisWiringTest {

    @Autowired
    private ApplicationEventPublisher events;

    @MockitoSpyBean
    private LeakAnalyser analyser;

    @Test
    void analysesOnceAnImportsResultsHaveBeenRefreshed() {
        events.publishEvent(new GamesImported("alice_test", 3));

        verify(analyser, timeout(5_000)).positionResultsRefreshed();
    }
}
