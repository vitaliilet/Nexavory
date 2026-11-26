package com.nexavory.transaction;
import java.util.*;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
public interface TransactionRepository extends JpaRepository<WalletTransaction,UUID>{
 @Query("select t from WalletTransaction t where t.senderId in (select w.id from Wallet w where w.userId=:user) or t.recipientId in (select w.id from Wallet w where w.userId=:user)")
 Page<WalletTransaction> history(@Param("user") UUID user,Pageable pageable);
}
