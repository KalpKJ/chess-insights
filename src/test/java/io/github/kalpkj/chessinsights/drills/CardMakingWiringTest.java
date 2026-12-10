package io.github.kalpkj.chessinsights.drills;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import io.github.kalpkj.chessinsights.analysis.LeaksAnalysed;

/** The analyser announces it's done; the card maker hears it. In the whole running app. */
@SpringBootTest
@ActiveProfiles("test")
class CardMakingWiringTest {

    @Autowired
    private ApplicationEventPublisher events;

    @MockitoSpyBean
    private CardMaker maker;

    @Test
    void makesCardsWhenTheAnalyserIsDone() {
        events.publishEvent(new LeaksAnalysed());

        // At least: the analyser's own run when the app started announces too.
        verify(maker, atLeastOnce()).leaksAnalysed(any());
    }
}
