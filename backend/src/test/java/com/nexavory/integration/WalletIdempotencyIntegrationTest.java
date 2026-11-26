package com.nexavory.integration;

import com.nexavory.common.ApiException;
import com.nexavory.wallet.Currency;
import com.nexavory.wallet.WalletService;
import com.nexavory.wallet.WalletRepository;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(
        named = "RUN_DB_TESTS",
        matches = "true"
)
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:postgresql://localhost:5432/nexavory_test",
        "spring.datasource.username=${DB_USER:postgres}",
        "spring.datasource.password=${DB_PASSWORD}",
        "app.jwt-secret=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
        "app.coingecko-api-key=",
        "app.stripe-test-key="
})
@Transactional
class WalletIdempotencyIntegrationTest {

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    WalletService wallets;

    @Autowired
    WalletRepository repository;

    @Autowired
    EntityManager em;

    private UUID user() {
        UUID id = UUID.randomUUID();

        jdbc.update("""
                INSERT INTO app_users
                    (id, email, password_hash, created_at)
                VALUES (?, ?, ?, now())
                """,
                id,
                id + "@test.invalid",
                "test-only"
        );

        return id;
    }

    private UUID wallet(UUID user) {
        return wallets.create(user, Currency.USD).id();
    }

    private BigDecimal balance(UUID id) {
        em.flush();
        em.clear();

        return repository.findById(id)
                .orElseThrow()
                .getBalance();
    }

    @Test
    void repeatedDepositCreditsOnlyOnce() {
        UUID user = user();
        UUID wallet = wallet(user);
        UUID key = UUID.randomUUID();

        var first = wallets.deposit(
                user, wallet, new BigDecimal("50.00"), key
        );

        var second = wallets.deposit(
                user, wallet, new BigDecimal("50.00"), key
        );

        assertEquals(first.getId(), second.getId());
        assertEquals(
                new BigDecimal("50.00"),
                balance(wallet)
        );
    }

    @Test
    void repeatedTransferDebitsOnlyOnce() {
        UUID sender = user();
        UUID recipient = user();

        UUID from = wallet(sender);
        UUID to = wallet(recipient);

        wallets.deposit(
                sender, from, new BigDecimal("100.00")
        );

        UUID key = UUID.randomUUID();

        var first = wallets.transfer(
                sender, from, to,
                new BigDecimal("20.00"), key
        );

        var second = wallets.transfer(
                sender, from, to,
                new BigDecimal("20.00"), key
        );

        assertEquals(first.getId(), second.getId());

        assertEquals(
                new BigDecimal("80.00"),
                balance(from)
        );

        assertEquals(
                new BigDecimal("20.00"),
                balance(to)
        );
    }

    @Test
    void sameRequestIdWithDifferentAmountIsRejected() {
        UUID user = user();
        UUID wallet = wallet(user);
        UUID key = UUID.randomUUID();

        wallets.deposit(
                user, wallet, new BigDecimal("50.00"), key
        );

        assertThrows(ApiException.class, () ->
                wallets.deposit(
                        user, wallet,
                        new BigDecimal("100.00"), key
                )
        );
    }

    @Test
    void differentRequestIdsCreateDifferentTransactions() {
        UUID user = user();
        UUID wallet = wallet(user);

        var first = wallets.deposit(
                user, wallet,
                new BigDecimal("50.00"),
                UUID.randomUUID()
        );

        var second = wallets.deposit(
                user, wallet,
                new BigDecimal("50.00"),
                UUID.randomUUID()
        );

        assertNotEquals(first.getId(), second.getId());

        assertEquals(
                new BigDecimal("100.00"),
                balance(wallet)
        );
    }
}