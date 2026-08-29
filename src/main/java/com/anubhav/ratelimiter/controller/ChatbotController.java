package com.anubhav.ratelimiter.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestTemplate;

import java.util.Map;
import java.util.HashMap;

@RestController
@RequestMapping("/api/chat")
public class ChatbotController {

    private final RestTemplate restTemplate;

    public ChatbotController() {
        this.restTemplate = new RestTemplate();
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> chat(@RequestBody Map<String, String> request) {
        String prompt = request.get("prompt");

        if (prompt == null || prompt.isEmpty()) {
            return ResponseEntity.badRequest().build();
        }

        // Call the Python ML Service for semantic caching
        try {
            Map<String, String> pythonReq = new HashMap<>();
            pythonReq.put("prompt", prompt);

            Map<String, Object> mlResponse = restTemplate.postForObject(
                    "http://localhost:8000/semantic-cache",
                    pythonReq,
                    Map.class
            );

            return ResponseEntity.ok(mlResponse);
        } catch (Exception e) {
            Map<String, Object> fallback = new HashMap<>();
            fallback.put("cache_hit", false);
            fallback.put("response", "Fallback LLM response for: " + prompt);
            return ResponseEntity.ok(fallback);
        }
    }
}
