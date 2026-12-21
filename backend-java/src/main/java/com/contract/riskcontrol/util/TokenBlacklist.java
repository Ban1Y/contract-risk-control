package com.contract.riskcontrol.util;

import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Date;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 进程内 JWT 黑名单：登出后令牌在过期前不可再使用。
 * 单实例部署足够；多实例部署可替换为 Redis 实现。
 */
@Component
public class TokenBlacklist {

    private final Map<String, Instant> revokedTokens = new ConcurrentHashMap<>();

    public void revoke(String token, Date expiration) {
        if (token == null || token.isBlank()) {
            return;
        }
        Instant expireAt = expiration != null
                ? expiration.toInstant()
                : Instant.now().plusSeconds(86400);
        revokedTokens.put(token, expireAt);
    }

    public boolean isRevoked(String token) {
        if (token == null) {
            return false;
        }
        Instant expireAt = revokedTokens.get(token);
        if (expireAt == null) {
            return false;
        }
        if (expireAt.isBefore(Instant.now())) {
            revokedTokens.remove(token);
            return false;
        }
        return true;
    }
}
