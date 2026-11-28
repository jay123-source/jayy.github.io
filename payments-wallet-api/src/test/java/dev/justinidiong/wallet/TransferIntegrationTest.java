package dev.justinidiong.wallet;

import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class TransferIntegrationTest {
    @Container static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine").withDatabaseName("wallet").withUsername("wallet").withPassword("wallet");
    @DynamicPropertySource static void db(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url",postgres::getJdbcUrl); registry.add("spring.datasource.username",postgres::getUsername); registry.add("spring.datasource.password",postgres::getPassword);
    }
    @Autowired TransferService service;
    @Autowired JdbcTemplate jdbc;
    @Autowired MockMvc mvc;

    @Test void transferIsDoubleEntryAndIdempotent() {
        UUID sender=UUID.randomUUID(), recipient=UUID.randomUUID(), from=UUID.randomUUID(), to=UUID.randomUUID();
        jdbc.update("INSERT INTO app_user(id,username,password_hash,role) VALUES (?,?,'x','CUSTOMER'),(?,?,'x','CUSTOMER')",sender,"test-sender-"+sender,recipient,"test-recipient-"+recipient);
        jdbc.update("INSERT INTO wallet(id,owner_id,currency,balance) VALUES (?,?,'NGN',1000),(?,?,'NGN',0)",from,sender,to,recipient);
        var first=service.transfer(from,to,new BigDecimal("125.50"),"test-key-"+UUID.randomUUID());
        var replay=service.transfer(from,to,new BigDecimal("125.50"),jdbc.queryForObject("SELECT idempotency_key FROM transfer WHERE id=?",String.class,first.id()));
        assertThat(replay.replayed()).isTrue();
        assertThat(jdbc.queryForObject("SELECT balance FROM wallet WHERE id=?",BigDecimal.class,from)).isEqualByComparingTo("874.50");
        assertThat(jdbc.queryForObject("SELECT balance FROM wallet WHERE id=?",BigDecimal.class,to)).isEqualByComparingTo("125.50");
        assertThat(jdbc.queryForObject("SELECT SUM(amount) FROM ledger_entry WHERE transfer_id=?",BigDecimal.class,first.id())).isEqualByComparingTo("0.00");
    }

    @Test void roleChecksAndAuditTrailWorkThroughHttp() throws Exception {
        mvc.perform(get("/api/v1/admin/ledger/health")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/admin/ledger/health").with(httpBasic("demo","change-me"))).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/admin/ledger/health").with(httpBasic("admin","change-me-too"))).andExpect(status().isOk()).andExpect(content().string("ledger-ready"));

        UUID sender=UUID.randomUUID(), recipient=UUID.randomUUID(), from=UUID.randomUUID(), to=UUID.randomUUID();
        jdbc.update("INSERT INTO app_user(id,username,password_hash,role) VALUES (?,?,'x','CUSTOMER'),(?,?,'x','CUSTOMER')",sender,"audit-sender-"+sender,recipient,"audit-recipient-"+recipient);
        jdbc.update("INSERT INTO wallet(id,owner_id,currency,balance) VALUES (?,?,'NGN',1000),(?,?,'NGN',0)",from,sender,to,recipient);
        String body = "{\"fromWallet\":\""+from+"\",\"toWallet\":\""+to+"\",\"amount\":\"12.50\"}";
        mvc.perform(post("/api/v1/transfers").with(httpBasic("demo","change-me"))
                .header("Idempotency-Key","audit-test-"+UUID.randomUUID()).contentType("application/json").content(body))
            .andExpect(status().isCreated());
        mvc.perform(get("/api/v1/admin/audit?limit=5").with(httpBasic("admin","change-me-too")))
            .andExpect(status().isOk()).andExpect(content().string(org.hamcrest.Matchers.containsString("TRANSFER_CREATED")));
        mvc.perform(get("/api/v1/admin/audit").with(httpBasic("demo","change-me"))).andExpect(status().isForbidden());
    }

    @Test void rateLimiterReturns429AfterAllowance() throws Exception {
        int limited = 0;
        for (int i=0; i<125; i++) {
            int code = mvc.perform(get("/api/v1/admin/audit?limit=1")
                .with(request -> { request.setRemoteAddr("198.51.100.44"); return request; })
                .with(httpBasic("demo","change-me")))
                .andReturn().getResponse().getStatus();
            if (code == 429) limited++;
        }
        assertThat(limited).isPositive();
    }

    @Test void openApiDocumentIsAvailableWithoutLogin() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk()).andExpect(content().string(org.hamcrest.Matchers.containsString("/api/v1/transfers")));
    }

    @Test void dashboardIsPublic() throws Exception {
        mvc.perform(get("/")).andExpect(status().isOk());
        mvc.perform(get("/index.html")).andExpect(status().isOk()).andExpect(content().string(org.hamcrest.Matchers.containsString("Ledger Lab")));
        mvc.perform(get("/app.js")).andExpect(status().isOk()).andExpect(content().string(org.hamcrest.Matchers.containsString("Run rate-limit check")));
    }
}
