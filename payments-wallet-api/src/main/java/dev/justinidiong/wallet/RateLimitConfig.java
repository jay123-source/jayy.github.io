package dev.justinidiong.wallet;

import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.HandlerInterceptor;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Configuration
public class RateLimitConfig implements WebMvcConfigurer {
    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();
    private record Window(long minute, int count) {}
    @Override public void addInterceptors(InterceptorRegistry registry) { registry.addInterceptor(limiter()); }
    private HandlerInterceptor limiter() {
        return new HandlerInterceptor() {
            @Override public boolean preHandle(HttpServletRequest req, HttpServletResponse res, Object handler) throws Exception {
                String key = req.getRemoteAddr() + ":" + req.getUserPrincipal();
                long minute = Instant.now().getEpochSecond() / 60;
                if (Instant.now().getEpochSecond() % 60 == 0) windows.entrySet().removeIf(entry -> entry.getValue().minute < minute - 1);
                Window w = windows.compute(key, (k, old) -> old == null || old.minute != minute ? new Window(minute,1) : new Window(minute,old.count+1));
                if (w.count <= 120) return true;
                res.setStatus(HttpStatus.TOO_MANY_REQUESTS.value()); res.setHeader("Retry-After", "60"); res.setContentType("application/json");
                res.getWriter().write("{\"error\":\"Rate limit exceeded\"}"); return false;
            }
        };
    }
}
