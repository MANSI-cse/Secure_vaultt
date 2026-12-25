package com.securevault.repository;

import com.securevault.model.AuditLog;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.springframework.stereotype.Repository;

@Repository
public class AuditLogRepository {
    private final CopyOnWriteArrayList<AuditLog> logs = new CopyOnWriteArrayList<>();

    public synchronized AuditLog append(AuditLog log) {
        logs.add(log);
        return log;
    }

    public synchronized String latestHashOr(String initialHash) {
        return logs.isEmpty() ? initialHash : logs.get(logs.size() - 1).currentHash();
    }

    public List<AuditLog> allInAppendOrder() {
        return List.copyOf(logs);
    }

    public List<AuditLog> latest(int limit) {
        ArrayList<AuditLog> ordered = new ArrayList<>(logs);
        ordered.sort(Comparator.comparing(AuditLog::timestamp).reversed());
        return ordered.stream().limit(limit).toList();
    }
}
