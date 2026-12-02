package kz.iitu.springlab.recommend;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.concurrent.CompletableFuture;

@Service
public class RecommendationService {

    private static final Logger log = LoggerFactory.getLogger(RecommendationService.class);

    // lab 13: takes the reader's username (identifier), not an entity,
    // because it runs outside the caller's transaction
    @Async
    public CompletableFuture<Void> refresh(String reader) {
        log.info("refreshing recommendations for {} on {}", reader, Thread.currentThread().getName());
        try {
            Thread.sleep(Duration.ofSeconds(2));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        log.info("recommendations for {} ready", reader);
        return CompletableFuture.completedFuture(null);
    }

    // lab 13 demo of a bug: this calls refresh() on "this", not through the Spring proxy,
    // so @Async is bypassed and the work runs synchronously on the request thread
    public void refreshViaSelf(String reader) {
        refresh(reader);
    }
}
