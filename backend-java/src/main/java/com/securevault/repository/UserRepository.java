package com.securevault.repository;

import com.securevault.model.VaultUser;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Repository;

@Repository
public class UserRepository {
    private final ConcurrentHashMap<String, VaultUser> byId = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, String> idByEmail = new ConcurrentHashMap<>();

    public Optional<VaultUser> findByEmail(String email) {
        String id = idByEmail.get(email);
        return id == null ? Optional.empty() : findById(id);
    }

    public Optional<VaultUser> findById(String id) {
        return Optional.ofNullable(byId.get(id));
    }

    public synchronized boolean saveIfEmailAvailable(VaultUser user) {
        if (idByEmail.containsKey(user.getEmail())) {
            return false;
        }
        byId.put(user.getId(), user);
        idByEmail.put(user.getEmail(), user.getId());
        return true;
    }

    public int count() {
        return byId.size();
    }
}
