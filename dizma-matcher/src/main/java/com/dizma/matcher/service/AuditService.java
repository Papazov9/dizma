package com.dizma.matcher.service;

import com.dizma.matcher.model.AuditLog;
import com.dizma.matcher.repository.AuditLogRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.LocalDateTime;
import java.util.List;

@Service
@Slf4j
@RequiredArgsConstructor
public class AuditService {
    
    private final AuditLogRepository auditLogRepository;
    private final ObjectMapper objectMapper = new ObjectMapper();
    
    /**
     * Log a simple action without old/new values
     */
    public void logAction(String action, String entityType, Long entityId, String description) {
        logAction(action, entityType, entityId, description, null, null);
    }
    
    /**
     * Log an action with old and new values
     */
    public void logAction(String action, String entityType, Long entityId, String description, 
                         Object oldValue, Object newValue) {
        try {
            AuditLog auditLog = AuditLog.builder()
                    .action(action)
                    .entityType(entityType)
                    .entityId(entityId)
                    .userId(getCurrentUserId())
                    .timestamp(LocalDateTime.now())
                    .description(description)
                    .oldValue(oldValue != null ? objectMapper.writeValueAsString(oldValue) : null)
                    .newValue(newValue != null ? objectMapper.writeValueAsString(newValue) : null)
                    .ipAddress(getClientIpAddress())
                    .userAgent(getUserAgent())
                    .build();
            
            auditLogRepository.save(auditLog);
            log.debug("Audit log created: {}", description);
        } catch (Exception e) {
            log.error("Failed to create audit log", e);
            // Don't throw exception to avoid disrupting business logic
        }
    }
    
    /**
     * Log a file upload action
     */
    public void logFileUpload(String fileName, String fileType, int recordsProcessed) {
        String description = String.format("Uploaded %s file '%s' with %d records", 
                                         fileType, fileName, recordsProcessed);
        logAction("FILE_UPLOAD", fileType.toUpperCase(), null, description);
    }
    
    /**
     * Log a match creation
     */
    public void logMatch(Long transactionId, Long invoiceId, String matchType, double confidence) {
        String description = String.format("Created %s match between transaction %d and invoice %d (confidence: %.2f%%)", 
                                         matchType, transactionId, invoiceId, confidence * 100);
        logAction("MATCH", "PaymentGroup", null, description);
    }
    
    /**
     * Log a manual link operation
     */
    public void logManualLink(String entityType, Long entityId, Long groupId) {
        String description = String.format("Manually linked %s %d to payment group %d", 
                                         entityType, entityId, groupId);
        logAction("MANUAL_LINK", entityType, entityId, description);
    }
    
    /**
     * Get audit logs for a specific entity
     */
    public List<AuditLog> getEntityAuditLogs(String entityType, Long entityId) {
        return auditLogRepository.findByEntityTypeAndEntityIdOrderByTimestampDesc(entityType, entityId);
    }
    
    /**
     * Get audit logs for a specific user
     */
    public List<AuditLog> getUserAuditLogs(String userId) {
        return auditLogRepository.findByUserIdOrderByTimestampDesc(userId);
    }
    
    /**
     * Get audit logs within a time range
     */
    public List<AuditLog> getAuditLogsByTimeRange(LocalDateTime start, LocalDateTime end) {
        return auditLogRepository.findByTimestampBetweenOrderByTimestampDesc(start, end);
    }
    
    /**
     * Get current authenticated user ID
     */
    private String getCurrentUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.isAuthenticated()) {
            return authentication.getName();
        }
        return "system";
    }
    
    /**
     * Get client IP address from request
     */
    private String getClientIpAddress() {
        try {
            ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.currentRequestAttributes();
            HttpServletRequest request = attributes.getRequest();
            
            // Check for forwarded IP
            String xForwardedFor = request.getHeader("X-Forwarded-For");
            if (xForwardedFor != null && !xForwardedFor.isEmpty()) {
                return xForwardedFor.split(",")[0].trim();
            }
            
            // Check for real IP
            String xRealIp = request.getHeader("X-Real-IP");
            if (xRealIp != null && !xRealIp.isEmpty()) {
                return xRealIp;
            }
            
            // Fall back to remote address
            return request.getRemoteAddr();
        } catch (Exception e) {
            return "unknown";
        }
    }
    
    /**
     * Get user agent from request
     */
    private String getUserAgent() {
        try {
            ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.currentRequestAttributes();
            HttpServletRequest request = attributes.getRequest();
            return request.getHeader("User-Agent");
        } catch (Exception e) {
            return "unknown";
        }
    }
} 