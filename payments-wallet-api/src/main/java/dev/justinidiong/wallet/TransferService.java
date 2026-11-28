package dev.justinidiong.wallet;

import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TransferService {
    private final JdbcTemplate db;
    public TransferService(JdbcTemplate db) { this.db = db; }

    public record TransferResult(UUID id, UUID fromWallet, UUID toWallet, BigDecimal amount, String currency, boolean replayed) {}

    @Transactional
    public TransferResult transfer(UUID from, UUID to, BigDecimal amount, String key) {
        if (from.equals(to)) throw new IllegalArgumentException("Wallets must be different");
        if (amount == null || amount.signum() <= 0 || amount.scale() > 2) throw new IllegalArgumentException("Amount must be positive with at most 2 decimal places");
        String currency = db.queryForObject("SELECT currency FROM wallet WHERE id=?", String.class, from);
        var existing = db.query("SELECT id,from_wallet,to_wallet,amount,currency FROM transfer WHERE idempotency_key=?", (rs,n) -> new TransferResult(rs.getObject(1,UUID.class), rs.getObject(2,UUID.class), rs.getObject(3,UUID.class), rs.getBigDecimal(4), rs.getString(5), true), key);
        if (!existing.isEmpty()) {
            var result = existing.getFirst();
            if (!result.fromWallet.equals(from) || !result.toWallet.equals(to) || result.amount.compareTo(amount) != 0) throw new IllegalArgumentException("Idempotency key was already used with different transfer details");
            return result;
        }
        String destinationCurrency = db.queryForObject("SELECT currency FROM wallet WHERE id=?", String.class, to);
        if (!currency.equals(destinationCurrency)) throw new IllegalArgumentException("Wallet currencies must match");
        UUID id = UUID.randomUUID();
        int inserted = db.update("INSERT INTO transfer(id,idempotency_key,from_wallet,to_wallet,amount,currency) VALUES (?,?,?,?,?,?) ON CONFLICT (idempotency_key) DO NOTHING", id,key,from,to,amount,currency);
        if (inserted == 0) throw new IllegalStateException("Concurrent request used this idempotency key; retry the request");
        var first = from.compareTo(to) < 0 ? from : to;
        var second = from.compareTo(to) < 0 ? to : from;
        db.queryForObject("SELECT id FROM wallet WHERE id=? FOR UPDATE", UUID.class, first);
        db.queryForObject("SELECT id FROM wallet WHERE id=? FOR UPDATE", UUID.class, second);
        int debited = db.update("UPDATE wallet SET balance=balance-? WHERE id=? AND balance>=?", amount,from,amount);
        if (debited != 1) throw new IllegalArgumentException("Insufficient funds");
        db.update("UPDATE wallet SET balance=balance+? WHERE id=?",amount,to);
        db.update("INSERT INTO ledger_entry(transfer_id,wallet_id,amount,currency) VALUES (?,?,?,?),(?,?,?,?)",id,from,amount.negate(),currency,id,to,amount,currency);
        return new TransferResult(id,from,to,amount,currency,false);
    }
}
