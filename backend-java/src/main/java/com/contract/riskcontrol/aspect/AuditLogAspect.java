package com.contract.riskcontrol.aspect;

import com.contract.riskcontrol.config.TraceIdFilter;
import com.contract.riskcontrol.entity.AuditLog;
import com.contract.riskcontrol.service.AuditLogService;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Pointcut;
import org.aspectj.lang.reflect.MethodSignature;
import org.slf4j.MDC;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * 审计日志切面：对所有写操作（POST/PUT/DELETE/PATCH）记录操作人、参数、结果与耗时。
 * 查询类请求由 {@link ApiLogAspect} 记录到应用日志，不落库，避免审计表膨胀。
 */
@Slf4j
@Aspect
@Component
public class AuditLogAspect {

    private static final Set<String> AUDITED_METHODS = Set.of("POST", "PUT", "DELETE", "PATCH");
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private final AuditLogService auditLogService;

    public AuditLogAspect(AuditLogService auditLogService) {
        this.auditLogService = auditLogService;
    }

    @Pointcut("execution(* com.contract.riskcontrol.controller..*.*(..))")
    public void controllerPointcut() {
    }

    @Around("controllerPointcut()")
    public Object around(ProceedingJoinPoint joinPoint) throws Throwable {
        ServletRequestAttributes attributes =
                (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attributes == null) {
            return joinPoint.proceed();
        }

        HttpServletRequest request = attributes.getRequest();
        String httpMethod = request.getMethod();
        if (!AUDITED_METHODS.contains(httpMethod)) {
            return joinPoint.proceed();
        }

        long startTime = System.currentTimeMillis();
        Throwable error = null;
        try {
            return joinPoint.proceed();
        } catch (Throwable ex) {
            error = ex;
            throw ex;
        } finally {
            try {
                recordAudit(joinPoint, request, httpMethod,
                        System.currentTimeMillis() - startTime, error);
            } catch (Exception e) {
                log.warn("[审计] 组装审计日志失败: {}", e.getMessage());
            }
        }
    }

    private void recordAudit(ProceedingJoinPoint joinPoint, HttpServletRequest request,
                             String httpMethod, long elapsedMs, Throwable error) {
        AuditLog auditLog = new AuditLog();
        auditLog.setTraceId(MDC.get(TraceIdFilter.TRACE_ID_MDC_KEY));
        auditLog.setHttpMethod(httpMethod);
        auditLog.setRequestUri(request.getRequestURI());
        auditLog.setAction(buildAction(joinPoint));
        auditLog.setParams(buildParams(joinPoint));
        auditLog.setSuccess(error == null ? 1 : 0);
        auditLog.setErrorMessage(error == null ? null : truncate(error.getMessage(), 500));
        auditLog.setElapsedMs(elapsedMs);
        auditLog.setClientIp(resolveClientIp(request));
        auditLog.setCreatedAt(LocalDateTime.now());

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.isAuthenticated()) {
            auditLog.setUsername(authentication.getName());
            auditLog.setRole(authentication.getAuthorities().stream()
                    .map(GrantedAuthority::getAuthority)
                    .findFirst()
                    .orElse(null));
        }

        auditLogService.record(auditLog);
    }

    private String buildAction(ProceedingJoinPoint joinPoint) {
        String className = joinPoint.getTarget().getClass().getSimpleName();
        String methodName = joinPoint.getSignature().getName();
        return className + "." + methodName;
    }

    private String buildParams(ProceedingJoinPoint joinPoint) {
        try {
            MethodSignature signature = (MethodSignature) joinPoint.getSignature();
            String[] paramNames = signature.getParameterNames();
            Object[] args = joinPoint.getArgs();
            if (paramNames == null || paramNames.length == 0) {
                return "{}";
            }

            Map<String, Object> paramMap = new LinkedHashMap<>();
            for (int i = 0; i < paramNames.length && i < args.length; i++) {
                Object arg = args[i];
                if (arg instanceof HttpServletRequest || arg instanceof HttpServletResponse) {
                    continue;
                }
                if (arg instanceof MultipartFile file) {
                    paramMap.put(paramNames[i], "[File: " + file.getOriginalFilename() + "]");
                    continue;
                }
                String name = paramNames[i];
                if (name.toLowerCase().contains("password")) {
                    paramMap.put(name, "***");
                    continue;
                }
                paramMap.put(name, arg);
            }
            String json = OBJECT_MAPPER.writeValueAsString(paramMap);
            // 双重保险：即使字段命名未命中 password，也对 JSON 中的密码字段脱敏
            json = json.replaceAll("(\"[^\"]*[Pp]assword\"\\s*:\\s*\")[^\"]*(\")", "$1***$2");
            return truncate(json, 1000);
        } catch (Exception e) {
            return "[参数解析失败]";
        }
    }

    private String resolveClientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (StringUtils.hasText(forwarded)) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    private String truncate(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        return value.length() <= maxLength ? value : value.substring(0, maxLength) + "...(truncated)";
    }
}
