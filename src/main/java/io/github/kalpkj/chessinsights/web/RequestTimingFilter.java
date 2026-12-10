package io.github.kalpkj.chessinsights.web;

import java.io.IOException;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.LongSupplier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Logs how long the app itself spends on each page, from the request reaching
 * it to the last byte it writes (#28). Comparing this with what a browser
 * measures shows whether a slow page is the app or the machine around it.
 */
@Component
public class RequestTimingFilter extends OncePerRequestFilter {

    private static final Logger LOG = LoggerFactory.getLogger(RequestTimingFilter.class);

    private final LongSupplier nanoTime;
    private final Consumer<String> log;

    public RequestTimingFilter() {
        this(System::nanoTime, LOG::info);
    }

    RequestTimingFilter(LongSupplier nanoTime, Consumer<String> log) {
        this.nanoTime = nanoTime;
        this.log = log;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return path.startsWith("/css/") || path.startsWith("/js/") || path.equals("/favicon.ico");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        long start = nanoTime.getAsLong();
        try {
            chain.doFilter(request, response);
        } finally {
            double ms = (nanoTime.getAsLong() - start) / 1_000_000.0;
            String query = request.getQueryString() == null ? "" : "?" + request.getQueryString();
            log.accept(String.format(Locale.ROOT, "%s %s%s -> %d in %.1f ms", request.getMethod(),
                    request.getRequestURI(), query, response.getStatus(), ms));
        }
    }
}
