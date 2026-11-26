package com.nexavory.integration;
import com.nexavory.card.CardService;
import com.nexavory.payment.QrService;
import com.nexavory.wallet.WalletService;
import com.nexavory.wallet.Currency;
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

@EnabledIfEnvironmentVariable(named="RUN_DB_TESTS",matches="true")
@SpringBootTest(properties={"spring.datasource.url=jdbc:postgresql://localhost:5432/nexavory_test","spring.datasource.username=${DB_USER:postgres}","spring.datasource.password=${DB_PASSWORD}","app.jwt-secret=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=","app.coingecko-api-key=","app.stripe-test-key="})
@Transactional
class PaymentsDatabaseTest {
    @Autowired JdbcTemplate jdbc;
    @Autowired WalletService wallets;
    @Autowired WalletRepository repository;
    @Autowired CardService cards;
    @Autowired QrService qr;
    @Autowired EntityManager em;
    private UUID user(){UUID id=UUID.randomUUID();jdbc.update("INSERT INTO app_users(id,email,password_hash,created_at) VALUES (?,?,?,now())",id,id+"@test.invalid","test-only");return id;}
    private UUID wallet(UUID user){return wallets.create(user,Currency.USD).id();}
    private BigDecimal balance(UUID id){em.flush();em.clear();return repository.findById(id).orElseThrow().getBalance();}
    @Test void repeatedCardPaymentDebitsOnlyOnce(){
        UUID user=user(),w=wallet(user);wallets.deposit(user,w,new BigDecimal("100.00"));
        var card=cards.create(user,w,"Test",new BigDecimal("50.00"));UUID key=UUID.randomUUID();
        var first=cards.pay(user,card.id(),key,"Demo shop","Food",new BigDecimal("20.00"));
        var again=cards.pay(user,card.id(),key,"Demo shop","Food",new BigDecimal("20.00"));
        assertEquals(first.id(),again.id());assertEquals(new BigDecimal("80.00"),balance(w));
    }
    @Test void qrTransfersOnlyOnce(){
        UUID payer=user(),recipient=user(),from=wallet(payer),to=wallet(recipient);wallets.deposit(payer,from,new BigDecimal("100.00"));
        var request=qr.create(recipient,to,new BigDecimal("25.00"));
        var first=qr.pay(payer,request.id(),from);var again=qr.pay(payer,request.id(),from);
        assertEquals(first.transactionId(),again.transactionId());assertEquals(new BigDecimal("75.00"),balance(from));assertEquals(new BigDecimal("25.00"),balance(to));
    }
}
