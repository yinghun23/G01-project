package com.g01.ticket.modules.system;

import com.g01.ticket.common.result.Result;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 健康检查，供容器探针使用，白名单放行、不校验 Token。
 */
@Slf4j
@Tag(name = "99-系统")
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class HealthController {

    private final JdbcTemplate jdbcTemplate;

    @Operation(summary = "健康检查", description = "返回服务状态与数据库连通性；数据库不可用时 db=DOWN 但 HTTP 仍为 200")
    @GetMapping("/health")
    public Result<Map<String, Object>> health() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("status", "UP");
        data.put("time", LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        try {
            jdbcTemplate.queryForObject("SELECT 1", Integer.class);
            data.put("db", "UP");
        } catch (Exception e) {
            data.put("db", "DOWN");
            log.warn("健康检查：数据库不可用 {}", e.getMessage());
        }
        return Result.ok(data);
    }
}
