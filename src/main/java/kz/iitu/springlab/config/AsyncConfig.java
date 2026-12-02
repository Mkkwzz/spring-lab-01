package kz.iitu.springlab.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

// lab 13: switches on @Async and @Scheduled
@Configuration
@EnableAsync
@EnableScheduling
public class AsyncConfig {
}
