package com.contract.riskcontrol.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;

/**
 * 链路追踪过滤器：
 * <ul>
 *     <li>透传或生成 traceId 并写入 MDC，日志 pattern 会输出该字段；</li>
 *     <li>通过响应头 X-Trace-Id 返回给前端，便于问题定位；</li>
 *     <li>单请求耗时超过阈值时打印慢请求告警。</li>
 * </ul>
 */
@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class TraceIdFilter extends OncePerRequestFilter {

    public static final String TRACE_ID_MDC_KEY = "traceId";
    public static final String TRACE_ID_HEADER = "X-Trace-Id";

    /** 慢请求阈值：2 秒 */
    private static final long SLOW_REQUEST_THRESHOLD_MS = 2000L;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String traceId = request.getHeader(TRACE_ID_HEADER);
        if (!StringUtils.hasText(traceId)) {
            traceId = UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        }

        MDC.put(TRACE_ID_MDC_KEY, traceId);
        response.setHeader(TRACE_ID_HEADER, traceId);

        long startTime = System.currentTimeMillis();
        try {
            filterChain.doFilter(request, response);
        } finally {
            long elapsed = System.currentTimeMillis() - startTime;
            if (elapsed > SLOW_REQUEST_THRESHOLD_MS) {
                log.warn("[慢请求告警] {} {} 耗时 {}ms（阈值 {}ms）",
                        request.getMethod(), request.getRequestURI(), elapsed, SLOW_REQUEST_THRESHOLD_MS);
            }
            MDC.remove(TRACE_ID_MDC_KEY);
        }
    }
}
