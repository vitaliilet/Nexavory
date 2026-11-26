package com.nexavory.payment;
import com.nexavory.common.ApiException;
import com.nexavory.wallet.Money;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.*;
import java.math.BigDecimal;
import java.time.Duration;
import java.net.http.HttpClient;
import java.util.*;
@RestController @RequestMapping("/api/payments/stripe")
public class StripeDemoController {
    private final RestClient client;
    private final String key;

    public StripeDemoController(@Value("${app.stripe-test-key:}") String key) {
        this.key = key;
        var factory = new JdkClientHttpRequestFactory(HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build());
        factory.setReadTimeout(Duration.ofSeconds(10));
        client = RestClient.builder().baseUrl("https://api.stripe.com").requestFactory(factory).build();
    }

    public record Create(@NotNull UUID requestId, @NotNull @Positive BigDecimal amount) {
    }

    public record Intent(String id, String status, String clientSecret, boolean simulation) {
    }

    @PostMapping("/intent")
    public Intent create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody Create r) {
        if (!key.startsWith("sk_test_"))
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Stripe test secret key required");
        Money.validate(r.amount());
        if (r.amount().compareTo(new BigDecimal("0.50")) < 0 || r.amount().compareTo(new BigDecimal("999999.99")) > 0)
            throw new ApiException(HttpStatus.BAD_REQUEST, "Stripe test amount out of range");
        var form = new LinkedMultiValueMap<String, String>();
        form.add("amount", r.amount().movePointRight(2).toBigIntegerExact().toString());
        form.add("currency", "usd");
        form.add("metadata[nexavory_user]", jwt.getSubject());
        try {
            Map<?, ?> response = client.post().uri("/v1/payment_intents").headers(h -> {
                h.setBearerAuth(key);
                h.set("Idempotency-Key", jwt.getSubject() + ":" + r.requestId());
            }).contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form).retrieve().body(Map.class);
            if (response == null || !Boolean.FALSE.equals(response.get("livemode")))
                throw new ApiException(HttpStatus.BAD_GATEWAY, "Unexpected Stripe response");
            return new Intent((String) response.get("id"), (String) response.get("status"), (String) response.get("client_secret"), true);
        } catch (RestClientResponseException ex) {
            System.err.println("Stripe HTTP status: " + ex.getStatusCode());
            throw new ApiException(HttpStatus.BAD_GATEWAY, "Stripe test request failed");
        } catch (RestClientException ex) {
            System.err.println("Stripe exception: " + ex.getClass().getSimpleName());
            throw new ApiException(HttpStatus.BAD_GATEWAY, "Stripe test request failed");
        }
    }
}