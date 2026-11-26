package com.nexavory.wallet;
import java.util.*;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
public interface WalletRepository extends JpaRepository<Wallet,UUID>{
 List<Wallet> findByUserId(UUID userId);
 Optional<Wallet> findByUserIdAndCurrency(UUID userId,Currency currency);
 @Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select w from Wallet w where w.id=:id") Optional<Wallet> lock(@Param("id") UUID id);
}
