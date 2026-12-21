package com.contract.riskcontrol.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * 启动期安全自检：
 * <ul>
 *     <li>JWT 密钥长度不足直接拒绝启动；</li>
 *     <li>生产环境（profile 含 prod）禁止使用示例密钥、通配 CORS、默认数据库与 MinIO 口令。</li>
 * </ul>
 * 本地开发环境仅打印告警，避免影响一键启动体验。
 */
@Slf4j
@Component
public class StartupSecurityValidator implements InitializingBean {

    private static final String DEFAULT_JWT_SECRET =
            "your-256-bit-secret-key-for-jwt-token-generation-must-be-long-enough";
    private static final int MIN_JWT_SECRET_LENGTH = 32;

    @Value("${jwt.secret:}")
    private String jwtSecret;

    @Value("${app.cors.allowed-origins:}")
    private String allowedOrigins;

    @Value("${spring.datasource.password:}")
    private String datasourcePassword;

    @Value("${minio.access-key:}")
    private String minioAccessKey;

    @Value("${minio.secret-key:}")
    private String minioSecretKey;

    @Value("${spring.profiles.active:}")
    private String activeProfiles;

    @Override
    public void afterPropertiesSet() {
        boolean production = isProduction();

        if (jwtSecret == null || jwtSecret.length() < MIN_JWT_SECRET_LENGTH) {
            throw new IllegalStateException(
                    "JWT 密钥强度不足：jwt.secret 至少需要 " + MIN_JWT_SECRET_LENGTH + " 个字符，请通过环境变量 JWT_SECRET 配置");
        }

        boolean weakJwtSecret = DEFAULT_JWT_SECRET.equals(jwtSecret);
        boolean wildcardCors = allowedOrigins != null && allowedOrigins.contains("*");
        boolean defaultDbPassword = "root123".equals(datasourcePassword);
        boolean defaultMinioCredential = "minioadmin".equals(minioSecretKey)
                || "minioadmin".equals(minioAccessKey);

        if (production) {
            if (weakJwtSecret) {
                throw new IllegalStateException("生产环境禁止使用示例 JWT 密钥，请设置环境变量 JWT_SECRET");
            }
            if (wildcardCors) {
                throw new IllegalStateException("生产环境禁止 CORS 通配，请通过 CORS_ALLOWED_ORIGINS 配置白名单");
            }
            if (defaultDbPassword) {
                throw new IllegalStateException("生产环境禁止使用默认数据库口令，请设置环境变量 DB_PASSWORD");
            }
            if (defaultMinioCredential) {
                throw new IllegalStateException("生产环境禁止使用默认 MinIO 账号，请设置 MINIO_ACCESS_KEY / MINIO_SECRET_KEY");
            }
            log.info("[安全自检] 生产环境配置校验通过");
            return;
        }

        if (weakJwtSecret) {
            log.warn("[安全自检] 正在使用示例 JWT 密钥，仅限本地开发；上线前请设置 JWT_SECRET");
        }
        if (wildcardCors) {
            log.warn("[安全自检] CORS 配置为通配，仅限本地开发；上线前请配置白名单");
        }
        if (defaultDbPassword || defaultMinioCredential) {
            log.warn("[安全自检] 正在使用默认数据库/MinIO 口令，仅限本地开发");
        }
    }

    private boolean isProduction() {
        if (activeProfiles == null || activeProfiles.isBlank()) {
            return false;
        }
        List<String> profiles = Arrays.stream(activeProfiles.split(","))
                .map(profile -> profile.trim().toLowerCase(Locale.ROOT))
                .toList();
        return profiles.contains("prod") || profiles.contains("production");
    }
}
