package io.github.kalpkj.chessinsights.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

/** How long the app itself spends on each page request (#28). */
class RequestTimingFilterTest {

    private final List<String> logged = new ArrayList<>();

    private RequestTimingFilter filterTaking(long... nanos) {
        Iterator<Long> clock = java.util.Arrays.stream(nanos).boxed().iterator();
        return new RequestTimingFilter(clock::next, logged::add);
    }

    @Test
    void logsEachPageWithItsStatusAndTime() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/players/Alice_Test/leaks");
        request.setQueryString("time=blitz");
        MockHttpServletResponse response = new MockHttpServletResponse();
        response.setStatus(200);

        filterTaking(1_000_000, 13_500_000).doFilter(request, response, new MockFilterChain());

        assertThat(logged).containsExactly("GET /players/Alice_Test/leaks?time=blitz -> 200 in 12.5 ms");
    }

    @Test
    void leavesStaticFilesOut() throws Exception {
        RequestTimingFilter filter = filterTaking();
        for (String path : List.of("/css/app.css", "/js/htmx.min.js", "/favicon.ico")) {
            filter.doFilter(new MockHttpServletRequest("GET", path), new MockHttpServletResponse(),
                    new MockFilterChain());
        }
        assertThat(logged).isEmpty();
    }
}
