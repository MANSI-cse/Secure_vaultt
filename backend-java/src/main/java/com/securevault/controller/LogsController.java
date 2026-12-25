package com.securevault.controller;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.securevault.model.AuditLog;
import com.securevault.model.VaultUser;
import com.securevault.repository.AuditLogRepository;
import com.securevault.repository.UserRepository;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/logs")
public class LogsController {
    private final AuditLogRepository logs;
    private final UserRepository users;

    public LogsController(AuditLogRepository logs, UserRepository users) {
        this.logs = logs;
        this.users = users;
    }

    @GetMapping
    Map<String, Object> list(@AuthenticationPrincipal VaultUser ignored) {
        List<Map<String, Object>> output = logs.latest(100).stream().map(this::toJson).toList();
        return Map.of("success", true, "logs", output);
    }

    private Map<String, Object> toJson(AuditLog log) {
        Map<String, Object> output = new LinkedHashMap<>();
        output.put("_id", log.id());
        VaultUser owner = log.userId() == null ? null : users.findById(log.userId()).orElse(null);
        if (owner == null) {
            output.put("userId", null);
        } else {
            output.put("userId", Map.of(
                    "_id", owner.getId(),
                    "id", owner.getId(),
                    "email", owner.getEmail(),
                    "riskScore", owner.getRiskScore()));
        }
        output.put("action", log.action());
        output.put("details", log.details());
        output.put("ipAddress", log.ipAddress());
        output.put("previousHash", log.previousHash());
        output.put("currentHash", log.currentHash());
        output.put("timestamp", log.timestamp());
        return output;
    }
}
