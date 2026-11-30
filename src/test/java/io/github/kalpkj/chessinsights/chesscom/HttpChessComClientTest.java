package io.github.kalpkj.chessinsights.chesscom;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withResourceNotFound;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServiceUnavailable;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withTooManyRequests;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.restclient.test.autoconfigure.RestClientTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.client.ExpectedCount;
import org.springframework.test.web.client.MockRestServiceServer;

/**
 * Tests the Chess.com client against a pretend Chess.com (MockRestServiceServer),
 * which answers with the sample files in src/test/resources/chesscom. No test
 * ever calls the real website.
 */
@RestClientTest(HttpChessComClient.class)
@Import(HttpChessComClientTest.SpyConfig.class)
@TestPropertySource(properties = {
        "chess-com.base-url=https://api.chess.test/pub",
        "chess-com.user-agent=chess-insights-test/1.0"})
class HttpChessComClientTest {

    private static final String BASE = "https://api.chess.test/pub";
    private static final String ALICE_ARCHIVES = BASE + "/player/alice_test/games/archives";
    private static final UUID ALICE = UUID.fromString("aaaaaaaa-0000-4000-8000-000000000001");
    private static final UUID BOB = UUID.fromString("bbbbbbbb-0000-4000-8000-000000000002");

    @Autowired
    private ChessComClient client;

    @Autowired
    private MockRestServiceServer chessCom;

    @Autowired
    private SleeperSpy sleeper;

    @BeforeEach
    void forgetEarlierWaits() {
        sleeper.waits.clear();
    }

    // --- reading the answers ---

    @Test
    void listsTheMonthsAPlayerHasGamesIn() throws IOException {
        chessCom.expect(requestTo(ALICE_ARCHIVES))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(sample("archives.json"), MediaType.APPLICATION_JSON));

        List<YearMonth> months = client.archiveMonths("alice_test");

        assertThat(months).containsExactly(YearMonth.of(2026, 9), YearMonth.of(2026, 10));
        chessCom.verify();
    }

    @Test
    void readsEveryGameInAMonth() throws IOException {
        chessCom.expect(requestTo(BASE + "/player/alice_test/games/2026/10"))
                .andRespond(withSuccess(sample("games-2026-10.json"), MediaType.APPLICATION_JSON));

        List<ChessComGame> games = client.games("alice_test", YearMonth.of(2026, 10));

        assertThat(games).hasSize(2);
        ChessComGame blitz = games.get(0);
        assertThat(blitz.uuid()).isEqualTo(UUID.fromString("0b1c2d3e-0000-4000-8000-000000000001"));
        assertThat(blitz.url()).isEqualTo("https://www.chess.com/game/live/100000000001");
        assertThat(blitz.timeControl()).isEqualTo("180+2");
        assertThat(blitz.timeClass()).isEqualTo("blitz");
        assertThat(blitz.rules()).isEqualTo("chess");
        assertThat(blitz.rated()).isTrue();
        assertThat(blitz.endedAt()).isEqualTo(Instant.ofEpochSecond(1_791_000_000L));
        assertThat(blitz.pgn()).startsWith("[Event \"Live Chess\"]").contains("1. e4 e5 2. Nf3");
        assertThat(blitz.white()).isEqualTo(new ChessComPlayer(ALICE, "alice_test", 1510, "win"));
        assertThat(blitz.black()).isEqualTo(new ChessComPlayer(BOB, "bob_test", 1490, "resigned"));

        ChessComGame daily = games.get(1);
        assertThat(daily.timeClass()).isEqualTo("daily");
        assertThat(daily.rated()).isFalse();
        assertThat(daily.white().result()).isEqualTo("agreed");
    }

    @Test
    void writesTheMonthWithTwoDigits() {
        chessCom.expect(requestTo(BASE + "/player/alice_test/games/2026/03"))
                .andRespond(withSuccess("{\"games\": []}", MediaType.APPLICATION_JSON));

        List<ChessComGame> games = client.games("alice_test", YearMonth.of(2026, 3));

        assertThat(games).isEmpty();
        chessCom.verify();
    }

    // --- manners ---

    @Test
    void saysWhoIsCallingWithAUserAgent() throws IOException {
        chessCom.expect(requestTo(ALICE_ARCHIVES))
                .andExpect(header("User-Agent", "chess-insights-test/1.0"))
                .andRespond(withSuccess(sample("archives.json"), MediaType.APPLICATION_JSON));

        client.archiveMonths("alice_test");

        chessCom.verify();
    }

    @Test
    void waitsAsLongAsItIsToldBeforeTryingAgain() throws IOException {
        chessCom.expect(requestTo(ALICE_ARCHIVES)).andRespond(withTooManyRequests().header("Retry-After", "3"));
        chessCom.expect(requestTo(ALICE_ARCHIVES))
                .andRespond(withSuccess(sample("archives.json"), MediaType.APPLICATION_JSON));

        List<YearMonth> months = client.archiveMonths("alice_test");

        assertThat(months).hasSize(2);
        assertThat(sleeper.waits).containsExactly(Duration.ofSeconds(3));
    }

    @Test
    void waitsLongerEachTimeWhenNotToldHowLong() throws IOException {
        chessCom.expect(requestTo(ALICE_ARCHIVES)).andRespond(withTooManyRequests());
        chessCom.expect(requestTo(ALICE_ARCHIVES)).andRespond(withTooManyRequests());
        chessCom.expect(requestTo(ALICE_ARCHIVES))
                .andRespond(withSuccess(sample("archives.json"), MediaType.APPLICATION_JSON));

        client.archiveMonths("alice_test");

        assertThat(sleeper.waits).containsExactly(Duration.ofSeconds(1), Duration.ofSeconds(2));
    }

    @Test
    void givesUpAfterBeingToldToSlowDownFourTimes() {
        chessCom.expect(ExpectedCount.times(4), requestTo(ALICE_ARCHIVES)).andRespond(withTooManyRequests());

        assertThatThrownBy(() -> client.archiveMonths("alice_test"))
                .isInstanceOf(ChessComUnavailableException.class);
        assertThat(sleeper.waits).hasSize(3);
        chessCom.verify();
    }

    // --- problems ---

    @Test
    void reportsAPlayerThatDoesNotExist() throws IOException {
        chessCom.expect(requestTo(BASE + "/player/nobody_test/games/archives"))
                .andRespond(withResourceNotFound()
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(sample("player-not-found.json")));

        assertThatThrownBy(() -> client.archiveMonths("nobody_test"))
                .isInstanceOf(ChessComPlayerNotFoundException.class)
                .hasMessageContaining("nobody_test");
    }

    @Test
    void reportsChessComBeingDown() {
        chessCom.expect(requestTo(ALICE_ARCHIVES)).andRespond(withServiceUnavailable());

        assertThatThrownBy(() -> client.archiveMonths("alice_test"))
                .isInstanceOf(ChessComUnavailableException.class);
    }

    // --- helpers ---

    private static String sample(String name) throws IOException {
        return new ClassPathResource("chesscom/" + name).getContentAsString(UTF_8);
    }

    /**
     * A spy: stands in for the real Sleeper and records every wait it's asked
     * for, instead of actually waiting. Tests stay fast and can check the waits.
     */
    static class SleeperSpy implements Sleeper {

        final List<Duration> waits = new ArrayList<>();

        @Override
        public void sleep(Duration duration) {
            waits.add(duration);
        }
    }

    @TestConfiguration
    static class SpyConfig {

        @Bean
        SleeperSpy sleeper() {
            return new SleeperSpy();
        }
    }
}
