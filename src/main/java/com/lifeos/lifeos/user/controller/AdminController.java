package com.lifeos.lifeos.user.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Small example of an ADMIN-only API. Access is enforced by SecurityConfig.
 * User registration must never allow clients to choose their own role.
 */
@RestController
@RequestMapping("/api/v1/admin")
public class AdminController {

    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> adminHealth() {
        return ResponseEntity.ok(Map.of(
                "status", "UP",
                "message", "Admin access verified"
        ));
    }
}
