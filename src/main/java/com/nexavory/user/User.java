package com.nexavory.user;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
@Entity @Table(name="app_users")
public class User {
 @Id private UUID id;
 @Column(nullable=false,unique=true,length=254) private String email;
 @Column(nullable=false,length=100) private String passwordHash;
 @Column(nullable=false) private Instant createdAt;
 protected User(){}
 public User(String email,String hash){this.id=UUID.randomUUID();this.email=email;this.passwordHash=hash;this.createdAt=Instant.now();}
 public UUID getId(){return id;} public String getEmail(){return email;} public String getPasswordHash(){return passwordHash;}
}
