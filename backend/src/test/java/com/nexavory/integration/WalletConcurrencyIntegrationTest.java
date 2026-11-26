package com.nexavory.integration;

import com.nexavory.common.ApiException;
import com.nexavory.wallet.Currency;
import com.nexavory.wallet.WalletService;
import com.nexavory.transaction.WalletTransaction;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named="RUN_DB_TESTS", matches="true")
@SpringBootTest(properties={"spring.datasource.url=jdbc:postgresql://localhost:5432/nexavory_test", "spring.datasource.username=${DB_USER:postgres}", "spring.datasource.password=${DB_PASSWORD}", "app.jwt-secret=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=", "app.coingecko-api-key=", "app.stripe-test-key="})
class WalletConcurrencyIntegrationTest {
    @Autowired JdbcTemplate jdbc;
    @Autowired WalletService wallets;
    private final List<UUID> users = new ArrayList<>();
    private UUID user() {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO app_users(id,email,password_hash,created_at) VALUES (?,?,?,now())", id,id+"@test.invalid","test-only");
        users.add(id);
        return id;
    }
    private UUID wallet(UUID user) { return wallets.create(user,Currency.USD).id(); }
    private BigDecimal money(String value) { return new BigDecimal(value); }
    private void balance(UUID wallet,String expected) {
        assertEquals(0,money(expected).compareTo(jdbc.queryForObject("SELECT balance FROM wallets WHERE id=?",BigDecimal.class,wallet)));
    }
    private <T> List<T> race(Callable<T> first, Callable<T> second) throws Exception {
        var pool=Executors.newFixedThreadPool(2);
        var ready=new CountDownLatch(2);
        var start=new CountDownLatch(1);
        try {
            Future<T> a=pool.submit(()->{ready.countDown(); if(!start.await(10,TimeUnit.SECONDS)) throw new TimeoutException(); return first.call();});
            Future<T> b=pool.submit(()->{ready.countDown(); if(!start.await(10,TimeUnit.SECONDS)) throw new TimeoutException(); return second.call();});
            assertTrue(ready.await(10,TimeUnit.SECONDS));
            start.countDown();
            return List.of(a.get(30,TimeUnit.SECONDS),b.get(30,TimeUnit.SECONDS));
        } finally {
            start.countDown(); pool.shutdownNow();
            assertTrue(pool.awaitTermination(35,TimeUnit.SECONDS),"Workers did not terminate");
        }
    }
    @AfterEach void cleanup() {
        // Only delete fixtures created by this test; each worker commits independently.
        for(UUID id:users) jdbc.update("DELETE FROM wallet_operation_requests WHERE user_id=?",id);
        for(UUID id:users) jdbc.update("DELETE FROM notifications WHERE user_id=?",id);
        for(UUID id:users) jdbc.update("DELETE FROM wallet_transactions WHERE sender_id IN (SELECT id FROM wallets WHERE user_id=?) OR recipient_id IN (SELECT id FROM wallets WHERE user_id=?)",id,id);
        for(UUID id:users) jdbc.update("DELETE FROM wallets WHERE user_id=?",id);
        for(UUID id:users) jdbc.update("DELETE FROM app_users WHERE id=?",id);
    }
    @Test void concurrentDuplicateDepositsCreditOnce() throws Exception {
        UUID u=user(), w=wallet(u), key=UUID.randomUUID();
        Callable<WalletTransaction> call=()->wallets.deposit(u,w,money("50.00"),key);
        var results=race(call,call);
        assertEquals(results.get(0).getId(),results.get(1).getId());
        balance(w,"50.00");
        assertEquals(1L,jdbc.queryForObject("SELECT count(*) FROM wallet_transactions WHERE recipient_id=?",Long.class,w));
    }
    @Test void concurrentDuplicateTransfersDebitOnce() throws Exception {
        UUID u=user(), v=user(), from=wallet(u), to=wallet(v), key=UUID.randomUUID();
        wallets.deposit(u,from,money("100.00"));
        Callable<WalletTransaction> call=()->wallets.transfer(u,from,to,money("20.00"),key);
        var results=race(call,call);
        assertEquals(results.get(0).getId(),results.get(1).getId());
        balance(from,"80.00"); balance(to,"20.00");
        assertEquals(1L,jdbc.queryForObject("SELECT count(*) FROM wallet_transactions WHERE sender_id=?",Long.class,from));
    }
    @Test void concurrentDistinctTransfersCannotOverdraw() throws Exception {
        UUID u=user(), v=user(), from=wallet(u), to=wallet(v);
        wallets.deposit(u,from,money("100.00"));
        Callable<Boolean> call=()->{
            try { wallets.transfer(u,from,to,money("80.00"),UUID.randomUUID()); return true; }
            catch(ApiException e) { assertEquals(409,e.status.value()); return false; }
        };
        var results=race(call,call);
        assertEquals(1,results.stream().filter(Boolean::booleanValue).count());
        balance(from,"20.00"); balance(to,"80.00");
    }
    @Test void failedTransferCanBeRetriedWithSameKey() {
        UUID u=user(), v=user(), from=wallet(u), to=wallet(v), key=UUID.randomUUID();
        assertThrows(ApiException.class,()->wallets.transfer(u,from,to,money("20.00"),key));
        assertEquals(0L,jdbc.queryForObject("SELECT count(*) FROM wallet_operation_requests WHERE user_id=? AND request_id=?",Long.class,u,key));
        wallets.deposit(u,from,money("50.00"));
        wallets.transfer(u,from,to,money("20.00"),key);
        balance(from,"30.00"); balance(to,"20.00");
    }
    @Test void anotherUsersWalletCannotBeDebitedOrFunded() {
        UUID owner=user(), outsider=user(), from=wallet(owner), to=wallet(outsider);
        wallets.deposit(owner,from,money("100.00"));
        assertEquals(404,assertThrows(ApiException.class,()->wallets.transfer(outsider,from,to,money("20.00"),UUID.randomUUID())).status.value());
        assertEquals(404,assertThrows(ApiException.class,()->wallets.deposit(outsider,from,money("20.00"),UUID.randomUUID())).status.value());
        balance(from,"100.00"); balance(to,"0.00");
    }
}
