package com.nexavory.auth;
import com.nexavory.user.*;
import com.nexavory.common.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;
import java.time.*;
import java.security.*;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
@Service
public class AuthService {
 private final UserRepository users; private final PasswordEncoder passwords; private final JwtEncoder encoder; private final JdbcTemplate jdbc;
 private final SecureRandom random=new SecureRandom();
 public AuthService(UserRepository users,PasswordEncoder passwords,JwtEncoder encoder,JdbcTemplate jdbc){this.users=users;this.passwords=passwords;this.encoder=encoder;this.jdbc=jdbc;}
 public record Tokens(String accessToken,String refreshToken,long expiresIn){}
 private String normalize(String email){return email.strip().toLowerCase(Locale.ROOT);}
 @Transactional public Tokens register(String email,String password){if(password.getBytes(StandardCharsets.UTF_8).length>72)throw new ApiException(HttpStatus.BAD_REQUEST,"Password exceeds 72 UTF-8 bytes");if(users.findByEmail(normalize(email)).isPresent())throw new ApiException(HttpStatus.CONFLICT,"Email already registered");var user=users.saveAndFlush(new User(normalize(email),passwords.encode(password)));return issue(user.getId());}
 @Transactional public Tokens login(String email,String password){var user=users.findByEmail(normalize(email)).orElseThrow(this::unauthorized);if(password.getBytes(StandardCharsets.UTF_8).length>72 || !passwords.matches(password,user.getPasswordHash()))throw unauthorized();return issue(user.getId());}
 @Transactional public Tokens refresh(String token){var ids=jdbc.query("DELETE FROM refresh_tokens WHERE token_hash=? AND expires_at > now() RETURNING user_id",(rs,i)->rs.getObject(1,UUID.class),hash(token));if(ids.isEmpty())throw unauthorized();return issue(ids.getFirst());}
 @Transactional public void logout(UUID user,String token){jdbc.update("DELETE FROM refresh_tokens WHERE user_id=? AND token_hash=?",user,hash(token));}
 private Tokens issue(UUID id){Instant now=Instant.now();var claims=JwtClaimsSet.builder().issuer("nexavory").subject(id.toString()).issuedAt(now).expiresAt(now.plusSeconds(900)).id(UUID.randomUUID().toString()).build();String access=encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(),claims)).getTokenValue();byte[] bytes=new byte[32];random.nextBytes(bytes);String refresh=Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);jdbc.update("INSERT INTO refresh_tokens(token_hash,user_id,expires_at) VALUES (?,?,?)",hash(refresh),id,Timestamp.from(now.plus(Duration.ofDays(7))));return new Tokens(access,refresh,900);}
 private String hash(String token){try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));}catch(NoSuchAlgorithmException e){throw new IllegalStateException(e);}}
 private ApiException unauthorized(){return new ApiException(HttpStatus.UNAUTHORIZED,"Invalid credentials or token");}
}
