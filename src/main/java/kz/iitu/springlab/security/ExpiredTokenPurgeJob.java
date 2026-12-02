package kz.iitu.springlab.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.concurrent.TimeUnit;

// lab 13: removes remember-me tokens that nobody can use any more
@Component
public class ExpiredTokenPurgeJob {

    private static final Logger log = LoggerFactory.getLogger(ExpiredTokenPurgeJob.class);

    private final JdbcClient jdbc;
    private final Duration validity;

    public ExpiredTokenPurgeJob(JdbcClient jdbc,
                                @Value("${app.security.remember-me-validity:14d}") Duration validity) {
        this.jdbc = jdbc;
        this.validity = validity;
    }

    @Scheduled(fixedDelay = 60, timeUnit = TimeUnit.SECONDS)
    void purgeExpiredTokens() {
        int purged = jdbc.sql("delete from persistent_logins where last_used < ?")
                .param(LocalDateTime.now().minus(validity))
                .update();
        log.info("{} expired remember-me tokens purged (thread {})", purged, Thread.currentThread().getName());
    }
}
