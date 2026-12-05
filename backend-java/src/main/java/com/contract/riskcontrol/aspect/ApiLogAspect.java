package com.contract.riskcontrol.aspect;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Pointcut;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.multipart.MultipartFile;

import java.util.LinkedHashMap;
import java.util.Map;

@Slf4j
@Aspect
@Component
public class ApiLogAspect {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    @Pointcut("execution(* com.contract.riskcontrol.controller..*.*(..))")
    public void controllerPointcut() {
    }

    @Around("controllerPointcut()")
    public Object around(ProceedingJoinPoint joinPoint) throws Throwable {
        ServletRequestAttributes attributes =
                (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();

        String method = "";
        String url = "";
        String queryString = "";

        if (attributes != null) {
            HttpServletRequest request = attributes.getRequest();
            method = request.getMethod();
            url = request.getRequestURI();
            queryString = request.getQueryString() != null ? request.getQueryString() : "";
        }

        String className = joinPoint.getTarget().getClass().getSimpleName();
        String methodName = joinPoint.getSignature().getName();
        String params = buildParams(joinPoint);

        log.info(">>> [{}] {} {} | {}.{} | params: {}",
                method, url, queryString, className, methodName, params);

        long startTime = System.currentTimeMillis();
        Object result;
        try {
            result = joinPoint.proceed();
        } catch (Throwable ex) {
            long elapsed = System.currentTimeMillis() - startTime;
            log.error("<<< [{}] {} | {}.{} | error: {} | elapsed: {}ms",
                    method, url, className, methodName, ex.getMessage(), elapsed);
            throw ex;
        }

        long elapsed = System.currentTimeMillis() - startTime;
        String resultJson = truncate(toJson(result), 2000);
        log.info("<<< [{}] {} | {}.{} | result: {} | elapsed: {}ms",
                method, url, className, methodName, resultJson, elapsed);

        return result;
    }

    private String buildParams(ProceedingJoinPoint joinPoint) {
        try {
            String[] paramNames = org.aspectj.lang.reflect.MethodSignature.class
                    .cast(joinPoint.getSignature())
                    .getParameterNames();
            Object[] args = joinPoint.getArgs();

            if (paramNames == null || paramNames.length == 0) {
                return "{}";
            }

            Map<String, Object> paramMap = new LinkedHashMap<>();
            for (int i = 0; i < paramNames.length; i++) {
                Object arg = args[i];
                if (arg instanceof HttpServletRequest) {
                    paramMap.put(paramNames[i], "[HttpServletRequest]");
                } else if (arg instanceof HttpServletResponse) {
                    paramMap.put(paramNames[i], "[HttpServletResponse]");
                } else if (arg instanceof MultipartFile file) {
                    paramMap.put(paramNames[i], "[File: " + file.getOriginalFilename() + "]");
                } else {
                    paramMap.put(paramNames[i], arg);
                }
            }
            return truncate(toJson(paramMap), 1000);
        } catch (Exception e) {
            return "[parse error: " + e.getMessage() + "]";
        }
    }

    private String toJson(Object obj) {
        try {
            return OBJECT_MAPPER.writeValueAsString(obj);
        } catch (Exception e) {
            return String.valueOf(obj);
        }
    }

    private String truncate(String str, int maxLen) {
        if (str == null) {
            return "null";
        }
        if (str.length() <= maxLen) {
            return str;
        }
        return str.substring(0, maxLen) + "...(truncated)";
    }
}
