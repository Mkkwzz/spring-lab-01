package kz.iitu.springlab.web;

import kz.iitu.springlab.recommend.RecommendationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/recommendations")
public class RecommendationController {

    private static final Logger log = LoggerFactory.getLogger(RecommendationController.class);

    private final RecommendationService service;

    public RecommendationController(RecommendationService service) {
        this.service = service;
    }

    // lab 13: POST /api/recommendations/{reader}/refresh -> 202 Accepted
    @PostMapping("/{reader}/refresh")
    public ResponseEntity<Map<String, String>> refresh(@PathVariable String reader,
                                                       @RequestParam(defaultValue = "false") boolean selfCall) {
        log.info("refresh requested for {} on {}", reader, Thread.currentThread().getName());
        if (selfCall) {
            service.refreshViaSelf(reader);
        } else {
            service.refresh(reader);
        }
        return ResponseEntity.accepted().body(Map.of("reader", reader, "status", "refresh scheduled"));
    }
}
