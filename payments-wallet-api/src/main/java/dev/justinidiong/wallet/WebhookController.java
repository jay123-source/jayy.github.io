package dev.justinidiong.wallet;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/webhooks")
public class WebhookController {
    private final JdbcTemplate db;
    public WebhookController(JdbcTemplate db) { this.db = db; }
    @PostMapping("/{provider}")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public String receive(@PathVariable String provider, @RequestHeader("X-Provider-Event-Id") String eventId,
                          @RequestHeader("X-Webhook-Signature") String signature, @RequestBody byte[] body) throws Exception {
        String secret = System.getenv().getOrDefault("WEBHOOK_SECRET", "local-webhook-secret");
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        byte[] expected = mac.doFinal(body);
        byte[] supplied;
        try { supplied = HexFormat.of().parseHex(signature); } catch (IllegalArgumentException e) { throw new IllegalArgumentException("Invalid webhook signature"); }
        if (!MessageDigest.isEqual(expected, supplied)) throw new IllegalArgumentException("Invalid webhook signature");
        String payload = new String(body, StandardCharsets.UTF_8);
        db.update("INSERT INTO webhook_event(id,provider,provider_event_id,payload) VALUES (?,?,?,?::jsonb) ON CONFLICT(provider,provider_event_id) DO NOTHING", UUID.randomUUID(),provider,eventId,payload);
        return "accepted";
    }
}
