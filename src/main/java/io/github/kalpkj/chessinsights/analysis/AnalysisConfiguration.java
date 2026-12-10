package io.github.kalpkj.chessinsights.analysis;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;

import io.github.kalpkj.chessinsights.engine.UciEngine;

/** The chess engine, if one is set up, and the one thread that uses it. */
@Configuration
class AnalysisConfiguration {

    // Only when stockfish.path names a program. @Lazy: started the first time
    // the analyser asks, on its own thread, so a wrong path is logged there
    // instead of stopping the whole app. close() tells it to quit.
    @Bean(destroyMethod = "close")
    @Lazy
    @ConditionalOnExpression("'${stockfish.path:}' != ''")
    UciEngine engine(@Value("${stockfish.path}") String path) {
        return UciEngine.start(path);
    }

    // One thread, so runs queue up instead of asking the engine at once. On
    // shutdown, shutdownNow stops waiting for a long analysis to finish.
    @Bean(destroyMethod = "shutdownNow")
    ExecutorService analysisExecutor() {
        return Executors.newSingleThreadExecutor(Thread.ofVirtual().name("analysis").factory());
    }
}
