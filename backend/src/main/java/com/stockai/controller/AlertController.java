package com.stockai.controller;

import com.stockai.entity.Alert;
import com.stockai.entity.User;
import com.stockai.service.AlertService;
import com.stockai.service.AuthService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/alerts")
@RequiredArgsConstructor
public class AlertController {

    private final AlertService alertService;
    private final AuthService authService;

    @GetMapping
    public ResponseEntity<List<Alert>> getAll() {
        return ResponseEntity.ok(alertService.findAll());
    }

    @GetMapping("/unread")
    public ResponseEntity<List<Alert>> getUnread() {
        return ResponseEntity.ok(alertService.findUnread());
    }

    @GetMapping("/unresolved")
    public ResponseEntity<List<Alert>> getUnresolved() {
        return ResponseEntity.ok(alertService.findUnresolved());
    }

    @GetMapping("/priority")
    public ResponseEntity<List<Alert>> getByPriority() {
        return ResponseEntity.ok(alertService.findActiveByPriority());
    }

    @GetMapping("/count")
    public ResponseEntity<Map<String, Long>> getCounts() {
        return ResponseEntity.ok(Map.of(
                "unread", alertService.countUnread(),
                "unresolved", alertService.countUnresolved()
        ));
    }

    @GetMapping("/{id}")
    public ResponseEntity<Alert> getById(@PathVariable Long id) {
        return alertService.findById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PatchMapping("/{id}/read")
    public ResponseEntity<Void> markAsRead(@PathVariable Long id) {
        alertService.markAsRead(id);
        return ResponseEntity.ok().build();
    }

    @PatchMapping("/read-all")
    public ResponseEntity<Void> markAllAsRead() {
        alertService.markAllAsRead();
        return ResponseEntity.ok().build();
    }

    @PatchMapping("/{id}/resolve")
    public ResponseEntity<Void> resolve(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails) {
        User user = authService.getCurrentUser(userDetails.getUsername());
        alertService.resolveAlert(id, user);
        return ResponseEntity.ok().build();
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        alertService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
