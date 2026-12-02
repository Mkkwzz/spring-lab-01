# Lab 13 — evidence (variant 2)

Syrym Yessengeldi, IT1-2411 IS. Variant 2: `BookService.byId` cached in **Redis**, `@Async` recommendation refresh,
`@Scheduled` expired token purge (`fixedDelay` 60 s), load test **250 ms · pool 20 · concurrency 200**.

Machine: AMD Ryzen 5 5600H (6 cores / 12 logical processors), 7 GB RAM, Windows 10, JDK 25 (Temurin), Spring Boot 4.1.1.
Redis 8.12.0 (portable Windows build) on localhost:6379. Load generator: **oha 1.17.0**, used for every run.

Method for every row: start the application, `oha -n 500 -c 50` as a warm-up (discarded), then
`oha -n 2000 -c 200` on the same URL. Client and server ran on the same machine.

## Task 1 — cache (Redis)

| Step | SQL in the log | Redis |
|---|---|---|
| `GET /api/books/1` (first) | `select ... from book where id = ?` | `books::1` created, `TTL` 599 s |
| `GET /api/books/1` (second) | none | hit |
| `PUT /api/books/1` (admin) | `update book ...` | `books::1` evicted (`KEYS books*` empty) |
| `GET /api/books/1` (after update) | `select ...` again | `books::1` again, `TTL` 600 s |

The cached value is the `Book` record (a DTO read with `JdbcClient`, `Serializable`), not a JPA entity.

## Task 2 — @Async (`POST /api/recommendations/{reader}/refresh`)

| Configuration | `curl -w %{time_total}` | Threads in the log |
|---|---|---|
| without `@EnableAsync` (before) | 2.575 / 2.068 / 2.067 s | `http-nio-8080-exec-8` for both lines |
| with `@EnableAsync` (after) | 0.570 (first call) / 0.067 / 0.066 s | caller `http-nio-8080-exec-3`, task `async-2` |
| self-invocation (`?selfCall=true`) | 2.068 / 2.067 s | `http-nio-8080-exec-5` for both lines |

The remaining ~66 ms is HTTP Basic authentication (BCrypt check of the password), not the task.

## Task 3 — @Scheduled

`ExpiredTokenPurgeJob.purgeExpiredTokens()` runs every 60 s after the previous run ended (`fixedDelay`):
`22:29:19 … 0 expired remember-me tokens purged (thread sched-1)`,
`22:30:19 … 1 expired remember-me tokens purged (thread sched-1)` — after one token with `last_used` 2026-10-01
was inserted; the fresh token stayed.

## Task 4 — ceiling from Little's law (computed before the run)

Throughput ceiling = threads / time per request = **20 / 0.25 s = 80 req/s**.
With 200 requests in flight, each one waits on average L / λ = 200 / 80 = **2.5 s**.
With virtual threads the pool no longer limits; the client does: 200 / 0.25 s = **800 req/s**.

## Task 4–5 — results (`oha -n 2000 -c 200`, after warm-up)

| Configuration | Concurrency | req/s | p50, ms | p99, ms | Errors |
|---|---|---|---|---|---|
| MVC, platform threads (pool of 20) | 200 | 79.3 | 3025 | 3794 | 0 |
| MVC, virtual threads | 200 | 707.7 | 254 | 789 | 0 |
| WebFlux, Mono.delay | 200 | 776.5 | 252 | 300 | 0 |
| WebFlux, Thread.sleep on the event loop | 200 | 47.6 | 3772 | 22119 | 0 |
| WebFlux, sleep on boundedElastic | 200 | 346.1 | 257 | 2009 | 0 |

Repeat of every run 15 minutes later, same commands (these are the runs on the screenshots in the report):

| Configuration | Concurrency | req/s | p50, ms | p99, ms | Errors |
|---|---|---|---|---|---|
| MVC, platform threads (pool of 20) | 200 | 79.3 | 3001 | 4069 | 0 |
| MVC, virtual threads | 200 | 715.3 | 253 | 291 | 0 |
| WebFlux, Mono.delay | 200 | 780.7 | 252 | 281 | 0 |
| WebFlux, Thread.sleep on the event loop | 200 | 47.6 | 4016 | 22124 | 0 |
| WebFlux, sleep on boundedElastic | 200 | 379.0 | 501 | 1010 | 0 |

Thread seen in one response: platform `http-nio-8080-exec-2`; virtual `VirtualThread[#67,tomcat-handler-1]/runnable@ForkJoinPool-1-worker-1`;
`/slow` `parallel-2`; `/blocking` `reactor-http-nio-2`; fixed `boundedElastic-1`.

## Explanation

1. With 20 platform threads and 250 ms per request Little's law gives 80 req/s; we measured 79.3 req/s, so the pool was the only limit, and 200 waiting clients ÷ 80 req/s = 2.5 s matches the measured average of 2.41 s and the p50 of 3.0 s.
2. Virtual threads remove the pool limit, so the limit becomes the 200 clients themselves: 200 / 0.25 s = 800 req/s, and we got 708 req/s with p50 254 ms, i.e. almost only the sleep.
3. WebFlux with `Mono.delay` reaches the same bound (776 req/s, p50 252 ms) because no thread waits — a timer completes the response — which shows that virtual threads and the event loop both make waiting cheap.
4. `Thread.sleep` on the event loop collapses throughput to 47.6 req/s: Reactor Netty has max(12 logical processors, 4) = 12 event-loop threads, and 12 / 0.25 s = 48 req/s, which is exactly what we measured.
5. `boundedElastic` recovers only part of it (346 and 379 req/s): the pool is capped at 10 × 12 = 120 threads, so the ceiling is 120 / 0.25 s = 480 req/s; the other 80 concurrent requests queue for a free elastic thread (p50 grows to 0.5 s in the repeat), and thread creation and the hand-off between pools take the rest.

What surprised me: in the first virtual-thread run the p99 (789 ms) was far above the p50; 68 requests took about 0.79 s. In the
repeat the p99 was 291 ms, so it was not the server work (each request still sleeps 250 ms). I think it was the burst of 200 new
TCP connections opened at once on Windows, some of which waited in the accept backlog before Tomcat took them. The p99 of
`/blocking` (22 s) is also much larger than 200 / 48 = 4.2 s: the event loop is not fair — a connection whose loop is busy waits
for that particular loop, not for any free thread. The platform-thread run shows a two-humped histogram: the first ~470 requests
answered in ≤0.63 s, the rest after about 3 s in the queue.
