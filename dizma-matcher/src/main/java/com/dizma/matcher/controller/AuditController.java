package com.dizma.matcher.controller;

import com.dizma.matcher.model.AuditLog;
import com.dizma.matcher.service.AuditService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/audit")
@RequiredArgsConstructor
@Slf4j
@CrossOrigin
public class AuditController {
    
    private final AuditService auditService;
    
    /**
     * Get audit logs for a specific entity
     */
    @GetMapping("/entity/{entityType}/{entityId}")
    public ResponseEntity<List<AuditLog>> getEntityAuditLogs(
            @PathVariable String entityType,
            @PathVariable Long entityId) {
        
        log.info("Fetching audit logs for {} with ID {}", entityType, entityId);
        List<AuditLog> logs = auditService.getEntityAuditLogs(entityType, entityId);
        return ResponseEntity.ok(logs);
    }
    
    /**
     * Get audit logs for a specific user
     */
    @GetMapping("/user/{userId}")
    public ResponseEntity<List<AuditLog>> getUserAuditLogs(@PathVariable String userId) {
        log.info("Fetching audit logs for user {}", userId);
        List<AuditLog> logs = auditService.getUserAuditLogs(userId);
        return ResponseEntity.ok(logs);
    }
    
    /**
     * Get audit logs within a time range
     */
    @GetMapping("/timerange")
    public ResponseEntity<List<AuditLog>> getAuditLogsByTimeRange(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime start,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime end) {
        
        log.info("Fetching audit logs from {} to {}", start, end);
        List<AuditLog> logs = auditService.getAuditLogsByTimeRange(start, end);
        return ResponseEntity.ok(logs);
    }
    
    /**
     * Get recent audit logs (last 100)
     */
    @GetMapping("/recent")
    public ResponseEntity<List<AuditLog>> getRecentAuditLogs(
            @RequestParam(defaultValue = "100") int limit) {
        
        log.info("Fetching {} most recent audit logs", limit);
        // For simplicity, just get logs from the last 7 days
        LocalDateTime start = LocalDateTime.now().minusDays(7);
        LocalDateTime end = LocalDateTime.now();
        List<AuditLog> logs = auditService.getAuditLogsByTimeRange(start, end);
        
        // Limit the results
        if (logs.size() > limit) {
            logs = logs.subList(0, limit);
        }
        
        return ResponseEntity.ok(logs);
    }
} 