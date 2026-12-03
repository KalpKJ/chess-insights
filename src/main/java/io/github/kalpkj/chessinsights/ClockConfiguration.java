package io.github.kalpkj.chessinsights;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Gives the app one clock to ask for "now". Classes that need the time ask
 * for a Clock instead of calling Instant.now(), so a test can hand them a
 * fixed one and know exactly what time they'll record.
 */
@Configuration
class ClockConfiguration {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
