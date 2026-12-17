package com.docuflow.cache;

import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class TokenBlacklistService {
    private final ConcurrentHashMap<String, Instant> mapBlacklist = new ConcurrentHashMap<>();

    public void blacklist(String jti, Instant expiresAt){
        if (jti != null && expiresAt != null)
            mapBlacklist.put(jti, expiresAt);
    }

    public boolean isBlacklisted(String jti){
        if (jti == null)
            return false;
        Instant expiresAt = mapBlacklist.get(jti);
        if (expiresAt == null)
            return false;
        if(expiresAt.isBefore(Instant.now())) {
            mapBlacklist.remove(jti);
            return false;
        }
        return true;
    }

    public void purgeExpired(){
        Instant now = Instant.now();
        mapBlacklist.entrySet().removeIf(entry -> entry.getValue().isBefore(now));
    }
}
