package com.arcadia.common.web;

import jakarta.servlet.http.HttpServletRequest;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Arrays;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.web.util.matcher.IpAddressMatcher;
import org.springframework.stereotype.Component;

// AI 辅助生成（S4.1）：落实 S1.5 A05 代理信任边界，仅当直连地址属于显式配置的可信代理时才读取转发头。
@Component
public class ClientIpResolver {
    private final List<IpAddressMatcher> trustedProxyMatchers;

    public ClientIpResolver(@Value("${arcadia.security.trusted-proxies:}") String trustedProxies) {
        if (trustedProxies == null || trustedProxies.isBlank()) {
            this.trustedProxyMatchers = List.of();
        } else {
            this.trustedProxyMatchers = Arrays.stream(trustedProxies.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(IpAddressMatcher::new)
                .toList();
        }
    }

    public String resolve(HttpServletRequest request) {
        String remoteAddr = normalizeIp(request.getRemoteAddr());
        if (!isTrustedProxy(remoteAddr)) {
            return remoteAddr;
        }
        String forwardedFor = request.getHeader("X-Forwarded-For");
        if (forwardedFor != null && !forwardedFor.isBlank()) {
            String[] hops = forwardedFor.split(",");
            for (int i = hops.length - 1; i >= 0; i--) {
                String candidate = normalizeIp(hops[i].trim());
                if (!candidate.isEmpty() && isValidLiteralIp(candidate) && !isTrustedProxy(candidate)) {
                    return candidate;
                }
            }
        }
        String realIp = request.getHeader("X-Real-IP");
        if (realIp != null && !realIp.isBlank()) {
            String candidate = normalizeIp(realIp.trim());
            if (!candidate.isEmpty() && isValidLiteralIp(candidate)) {
                return candidate;
            }
        }
        return remoteAddr;
    }

    private boolean isTrustedProxy(String ip) {
        if (trustedProxyMatchers.isEmpty() || ip == null || ip.isEmpty()) {
            return false;
        }
        for (IpAddressMatcher matcher : trustedProxyMatchers) {
            try {
                if (matcher.matches(ip)) {
                    return true;
                }
            } catch (IllegalArgumentException ignored) {
                // 非法地址字面量不予信任
            }
        }
        return false;
    }

    private String normalizeIp(String raw) {
        if (raw == null) {
            return "unknown";
        }
        String trimmed = raw.trim();
        if (trimmed.startsWith("[") && trimmed.endsWith("]") && trimmed.length() > 2) {
            return trimmed.substring(1, trimmed.length() - 1);
        }
        return trimmed;
    }

    private boolean isValidLiteralIp(String ip) {
        if (!ip.matches("^[0-9a-fA-F:.]+$")) {
            return false;
        }
        try {
            InetAddress.getByName(ip);
            return true;
        } catch (UnknownHostException ex) {
            return false;
        }
    }
}
