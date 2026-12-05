package com.arcadia.infrastructure.redis;

// AI 辅助生成（S4.1）：遵循 S1.2 §8.1 与 S1.4 §3.3，严格隔离安全状态与公共展示缓存命名空间。
public final class RedisKey {
    public static final String AUTH_INTEGRITY_EPOCH = "arcadia:auth:integrity:epoch";

    private RedisKey() {}

    public static String revokedToken(String jti) {
        return "arcadia:auth:revoked:" + jti;
    }

    public static String registerIpLimit(String clientIp) {
        return "arcadia:auth:register-limit:ip:" + clientIp;
    }

    public static String loginIpLimit(String clientIp) {
        return "arcadia:auth:login-limit:ip:" + clientIp;
    }

    public static String loginAccountFailureLimit(String identifierType, String normalizedIdentifier) {
        return "arcadia:auth:login-limit:acct:" + identifierType + ":" + normalizedIdentifier;
    }

    public static String gameDetailCache(long gameId) {
        return "arcadia:cache:game:" + gameId;
    }

    public static String homeCache() {
        return "arcadia:cache:home";
    }
    public static String orderLimit(long userId){return "arcadia:trade:order-limit:"+userId;}
}
