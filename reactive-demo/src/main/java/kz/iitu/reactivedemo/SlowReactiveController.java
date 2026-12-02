package kz.iitu.reactivedemo;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.time.Duration;
import java.util.Map;

// lab 13, variant 2: the same 250 ms delay as /api/slow in the catalogue, three ways
@RestController
class SlowReactiveController {

    private static final Duration DELAY = Duration.ofMillis(250);

    // non-blocking: a timer fires after 250 ms, no thread waits in between
    @GetMapping("/slow")
    Mono<Map<String, Object>> slow() {
        return Mono.delay(DELAY)
                .map(t -> Map.of("ok", true,
                        "thread", Thread.currentThread().getName()));
    }

    // the mistake: Thread.sleep holds an event-loop thread for 250 ms
    @GetMapping("/blocking")
    Mono<Map<String, Object>> blocking() throws InterruptedException {
        Thread.sleep(DELAY.toMillis());
        return Mono.just(Map.of("ok", true,
                "thread", Thread.currentThread().getName()));
    }

    // the fix: the sleep stays, but runs on boundedElastic instead of the event loop
    @GetMapping("/blocking-fixed")
    Mono<Map<String, Object>> blockingFixed() {
        return Mono.fromCallable(() -> {
                    Thread.sleep(DELAY.toMillis());
                    return Map.<String, Object>of("ok", true,
                            "thread", Thread.currentThread().getName());
                })
                .subscribeOn(Schedulers.boundedElastic());
    }
}
