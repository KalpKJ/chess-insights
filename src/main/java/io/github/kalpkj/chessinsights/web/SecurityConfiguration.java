package io.github.kalpkj.chessinsights.web;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * The sign-in (#32). With chess-insights.owner.password-hash set (online,
 * from the host's settings, never Git), one owner account exists and only it
 * may import; the drill page asks {@link Ownership} before saving an answer.
 * Unset (the laptop, the tests), nothing needs signing in.
 *
 * Every page may be read by anyone. Every form that posts carries a CSRF
 * token, which Thymeleaf adds to forms by itself, so another site can't post
 * a form here in a signed-in owner's name.
 *
 * It's also a WebMvcConfigurer (for the /login page) on purpose: page tests
 * (@WebMvcTest) load WebMvcConfigurers, so they run with these same rules.
 */
@Configuration
class SecurityConfiguration implements WebMvcConfigurer {

    private final String ownerName;
    private final String passwordHash;

    SecurityConfiguration(@Value("${chess-insights.owner.username:owner}") String ownerName,
            @Value("${chess-insights.owner.password-hash:}") String passwordHash) {
        this.ownerName = ownerName;
        this.passwordHash = passwordHash.strip();
    }

    @Bean
    Ownership ownership() {
        return new Ownership(!passwordHash.isEmpty());
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        boolean ownerMode = !passwordHash.isEmpty();
        http.authorizeHttpRequests(requests -> {
            if (ownerMode) {
                requests.requestMatchers(HttpMethod.POST, "/import").hasRole("OWNER");
            }
            requests.anyRequest().permitAll();
        });
        http.formLogin(login -> login.loginPage("/login").defaultSuccessUrl("/", false));
        http.logout(logout -> logout.logoutSuccessUrl("/"));
        return http.build();
    }

    // The owner, if one is set: the password only as a BCrypt hash ({bcrypt}
    // tells Spring which way it was hashed). Unset, no one can sign in, and
    // Spring doesn't make up a user with a password printed in the log.
    @Bean
    UserDetailsService users() {
        if (passwordHash.isEmpty()) {
            return new InMemoryUserDetailsManager();
        }
        return new InMemoryUserDetailsManager(User.withUsername(ownerName)
                .password("{bcrypt}" + passwordHash).roles("OWNER").build());
    }

    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        registry.addViewController("/login").setViewName("login");
    }
}
