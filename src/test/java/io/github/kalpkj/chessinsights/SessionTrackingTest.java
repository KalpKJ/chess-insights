package io.github.kalpkj.chessinsights;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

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
        HttpClient client = HttpClient.newHttpClient();

        // A first visit, with no cookie yet: the form's CSRF token is kept in
        // a new session, so this answer starts one.
        HttpResponse<String> page = client.send(
                HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/import")).build(),
                HttpResponse.BodyHandlers.ofString());
        String cookie = page.headers().firstValue("Set-Cookie").orElseThrow();
        assertThat(cookie).startsWith("JSESSIONID=");
        assertThat(page.body()).doesNotContainIgnoringCase("jsessionid");

        // Then the form, with its token and the cookie. "ab" is refused before Chess.com is asked.
        Matcher token = Pattern.compile("name=\"_csrf\" value=\"([^\"]+)\"").matcher(page.body());
        assertThat(token.find()).isTrue();
        HttpRequest form = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/import"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .header("Cookie", cookie.split(";")[0])
                .POST(HttpRequest.BodyPublishers.ofString("username=ab&_csrf=" + token.group(1)))
                .build();

        // Java's HttpClient doesn't follow redirects unless asked, so we see the redirect itself.
        HttpResponse<Void> response = client.send(form, HttpResponse.BodyHandlers.discarding());

        assertThat(response.statusCode()).isEqualTo(302);
        assertThat(response.headers().firstValue("Location")).hasValueSatisfying(location ->
                assertThat(location).doesNotContainIgnoringCase("jsessionid"));
    }
}
