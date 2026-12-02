package kz.iitu.springlab.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.rememberme.JdbcTokenRepositoryImpl;
import org.springframework.security.web.authentication.rememberme.PersistentTokenRepository;

import javax.sql.DataSource;
import java.time.Duration;

@Configuration
@EnableWebSecurity
public class SecurityConfiguration {

    // lab 12/13: the REST API (loans, books, recommendations) gets its own chain, checked before the page chain.
    // Every call carries HTTP Basic credentials and no session is created, so there is
    // no session cookie a forged cross-site request could ride on; CSRF tokens are
    // therefore not used here (the page chain below keeps them).
    @Bean
    @Order(1)
    SecurityFilterChain apiChain(HttpSecurity http) throws Exception {
        http
            .securityMatcher("/api/loans/**", "/api/books/**", "/api/recommendations/**", "/api/slow")
            .authorizeHttpRequests(auth -> auth
                // lab 13 load test only: remove this permission before merging
                .requestMatchers("/api/slow").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/books/**").hasAnyRole("USER", "ADMIN")
                .requestMatchers("/api/books/**").hasRole("ADMIN")
                .anyRequest().hasAnyRole("USER", "ADMIN"))
            .httpBasic(Customizer.withDefaults())
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .csrf(csrf -> csrf.disable());
        return http.build();
    }

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http, PersistentTokenRepository tokenRepository,
                                    @Value("${app.security.remember-me-validity:14d}") Duration validity) throws Exception {
        http
            .authorizeHttpRequests(auth -> auth
                // rules are checked top to bottom, the first match wins
                .requestMatchers("/", "/index.html", "/login", "/css/**", "/error").permitAll()
                .requestMatchers("/register").permitAll()                     // variant 2
                .requestMatchers(HttpMethod.GET, "/books/**").hasAnyRole("USER", "ADMIN")
                .requestMatchers("/books/**").hasRole("ADMIN")              // create, edit, delete
                .requestMatchers("/admin/**").hasRole("ADMIN")
                .anyRequest().denyAll())                                     // forgotten URL = closed
            .formLogin(form -> form.permitAll())
            // lab 13: persistent remember-me, tokens are kept in the persistent_logins table
            .rememberMe(rm -> rm.tokenRepository(tokenRepository).tokenValiditySeconds((int) validity.toSeconds()))
            .logout(logout -> logout.logoutSuccessUrl("/?logout"));
        return http.build();
    }

    @Bean
    PersistentTokenRepository persistentTokenRepository(DataSource dataSource) {
        JdbcTokenRepositoryImpl repo = new JdbcTokenRepositoryImpl();
        repo.setDataSource(dataSource);
        return repo;
    }

    // "Is this the right password?" — BCrypt with a random per-hash salt, work factor 10
    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
