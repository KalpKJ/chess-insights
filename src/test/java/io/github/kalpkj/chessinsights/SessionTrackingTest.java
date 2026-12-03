package io.github.kalpkj.chessinsights;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;

/**
 * The import page keeps its outcome in the HTTP session for one redirect.
 * A session id must travel in a cookie, never in the address: addresses end
 * up in history, bookmarks and logs, where anyone who reads one could take
 * over the session.
 *
 * This needs the real web server (Tomcat), since it's Tomcat that would put
 * the id in the address; MockMvc never does.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class SessionTrackingTest {

    @LocalServerPort
    private int port;

    @Test
    void neverPutsTheSessionIdInTheAddress() throws Exception {
        // A first visit, with no cookie yet. "ab" is refused before Chess.com is asked.
        HttpRequest form = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/import"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString("username=ab"))
                .build();

        // Java's HttpClient doesn't follow redirects unless asked, so we see the redirect itself.
        HttpResponse<Void> response = HttpClient.newHttpClient()
                .send(form, HttpResponse.BodyHandlers.discarding());

        assertThat(response.statusCode()).isEqualTo(302);
        assertThat(response.headers().firstValue("Location")).hasValueSatisfying(location ->
                assertThat(location).doesNotContainIgnoringCase("jsessionid"));
        assertThat(response.headers().firstValue("Set-Cookie")).hasValueSatisfying(cookie ->
                assertThat(cookie).startsWith("JSESSIONID="));
    }
}
