package dev.justinidiong.wallet;

import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.core.Authentication;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
public class TransferController {
    private final TransferService transfers;
    private final JdbcTemplate db;
    public TransferController(TransferService transfers, JdbcTemplate db) { this.transfers = transfers; this.db = db; }
    public record TransferRequest(@NotNull UUID fromWallet, @NotNull UUID toWallet, @NotNull @DecimalMin("0.01") @Digits(integer=17,fraction=2) BigDecimal amount) {}
    @PostMapping("/transfers") @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('CUSTOMER','ADMIN')")
    @Transactional
    public TransferService.TransferResult transfer(@RequestHeader("Idempotency-Key") @NotBlank @Size(max=120) String key, @Valid @RequestBody TransferRequest body, Authentication actor) {
        var result = transfers.transfer(body.fromWallet,body.toWallet,body.amount,key);
        if (!result.replayed()) db.update("INSERT INTO audit_log(actor,action,target,details) VALUES (?, 'TRANSFER_CREATED', ?, jsonb_build_object('amount',?,'currency',?))", actor.getName(), result.id().toString(), result.amount(), result.currency());
        return result;
    }
    @GetMapping("/admin/ledger/health") @PreAuthorize("hasRole('ADMIN')")
    public String ledgerHealth() { return "ledger-ready"; }
}
