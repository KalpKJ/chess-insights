package io.github.kalpkj.chessinsights.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The keep-awake address (#32). A cron job asks for it every 10 minutes so
 * Render never puts the app to sleep, and Render's health check asks for it
 * after each deploy. It never touches the database, so those visits don't
 * keep Neon's database awake (or use its free compute hours).
 */
@RestController
class PingController {

    @GetMapping("/ping")
    String ping() {
        return "ok";
    }
}
