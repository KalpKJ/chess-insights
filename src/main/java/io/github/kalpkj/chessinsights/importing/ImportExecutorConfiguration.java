package io.github.kalpkj.chessinsights.importing;

import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Where background imports run. Tests use their own, so nothing waits on a clock. */
@Configuration
class ImportExecutorConfiguration {

    // A virtual thread (Java 21) per import: cheap to start, and an import
    // spends most of its time waiting on Chess.com and the database anyway.
    @Bean(destroyMethod = "close")
    Executor importExecutor() {
        return Executors.newVirtualThreadPerTaskExecutor();
    }
}
