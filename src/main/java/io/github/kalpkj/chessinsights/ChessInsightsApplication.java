package io.github.kalpkj.chessinsights;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Where the app starts. Spring Boot scans this package for classes marked
 * with annotations like @Controller, creates them, connects them to each
 * other and to the database, and starts a web server on port 8080.
 */
@SpringBootApplication
public class ChessInsightsApplication {

    public static void main(String[] args) {
        SpringApplication.run(ChessInsightsApplication.class, args);
    }
}
