package io.github.kalpkj.chessinsights.chesscom;

import java.time.Duration;
import java.time.YearMonth;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

/**
 * Reads Chess.com's public API over HTTP.
 *
 * Polite by design: every request says who's calling (User-Agent), and when
 * Chess.com answers "429 Too Many Requests" it waits and tries again, as long
 * as Chess.com asks (Retry-After) or 1, 2, then 4 seconds, giving up after
 * four attempts.
 */
@Component
class HttpChessComClient implements ChessComClient {

    static final int MAX_ATTEMPTS = 4;

    private final RestClient rest;
    private final Sleeper sleeper;

    HttpChessComClient(RestClient.Builder builder,
                       @Value("${chess-com.base-url}") String baseUrl,
                       @Value("${chess-com.user-agent}") String userAgent,
                       Sleeper sleeper) {
        this.rest = builder
                .baseUrl(baseUrl)
                .defaultHeader(HttpHeaders.USER_AGENT, userAgent)
                .build();
        this.sleeper = sleeper;
    }

    @Override
    public List<YearMonth> archiveMonths(String username) {
        ChessComJson.Archives body = get(username, ChessComJson.Archives.class,
                "/player/{username}/games/archives", username);
        return body.archives().stream().map(HttpChessComClient::monthOf).toList();
    }

    @Override
    public List<ChessComGame> games(String username, YearMonth month) {
        ChessComJson.Games body = get(username, ChessComJson.Games.class,
                "/player/{username}/games/{year}/{month}",
                username, month.getYear(), "%02d".formatted(month.getMonthValue()));
        return body.games().stream().map(ChessComJson.Game::toGame).toList();
    }

    /** One GET, retried while Chess.com asks us to slow down. */
    private <T> T get(String username, Class<T> type, String path, Object... pathValues) {
        for (int attempt = 1; ; attempt++) {
            try {
                return rest.get()
                        .uri(path, pathValues)
                        .retrieve()
                        .onStatus(status -> status.value() == 404, (request, response) -> {
                            throw new ChessComPlayerNotFoundException(username);
                        })
                        .body(type);
            } catch (HttpClientErrorException.TooManyRequests e) {
                if (attempt == MAX_ATTEMPTS) {
                    throw new ChessComUnavailableException(
                            "Chess.com asked us to slow down " + MAX_ATTEMPTS + " times in a row", e);
                }
                sleeper.sleep(waitBefore(attempt, e.getResponseHeaders()));
            } catch (HttpServerErrorException e) {
                throw new ChessComUnavailableException("Chess.com answered with an error: " + e.getStatusCode(), e);
            } catch (ResourceAccessException e) {
                throw new ChessComUnavailableException("Couldn't reach Chess.com", e);
            }
        }
    }

    /** As long as Retry-After says, or 1, 2, 4 seconds if it doesn't say. */
    static Duration waitBefore(int attempt, HttpHeaders headers) {
        String retryAfter = headers == null ? null : headers.getFirst(HttpHeaders.RETRY_AFTER);
        if (retryAfter != null && retryAfter.matches("[0-9]+")) {
            return Duration.ofSeconds(Long.parseLong(retryAfter));
        }
        return Duration.ofSeconds(1L << (attempt - 1));
    }

    /** ".../games/2026/09" becomes 2026-09. */
    static YearMonth monthOf(String archiveUrl) {
        String[] parts = archiveUrl.split("/");
        return YearMonth.of(Integer.parseInt(parts[parts.length - 2]), Integer.parseInt(parts[parts.length - 1]));
    }
}
