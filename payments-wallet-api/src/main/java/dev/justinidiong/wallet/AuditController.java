package dev.justinidiong.wallet;

import java.util.List;
import java.util.Map;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/audit")
@PreAuthorize("hasRole('ADMIN')")
public class AuditController {
    private final JdbcTemplate db;
    public AuditController(JdbcTemplate db) { this.db = db; }

    @GetMapping
    public List<Map<String, Object>> recent(@RequestParam(defaultValue = "10") @Min(1) @Max(100) int limit) {
        return db.queryForList("SELECT id, actor, action, target, details::text AS details, created_at FROM audit_log ORDER BY id DESC LIMIT ?", limit);
    }
}
