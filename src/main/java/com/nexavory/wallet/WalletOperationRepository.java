package com.nexavory.wallet;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.UUID;

@Repository
public class WalletOperationRepository {

    private final JdbcTemplate jdbc;

    public WalletOperationRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public boolean reserve(
            UUID userId,
            UUID requestId,
            String operation,
            UUID senderId,
            UUID recipientId,
            BigDecimal amount
    ) {
        int inserted = jdbc.update("""
                INSERT INTO wallet_operation_requests
                    (user_id, request_id, operation,
                     sender_id, recipient_id, amount)
                VALUES (?, ?, ?, ?, ?, ?)
                ON CONFLICT (user_id, request_id) DO NOTHING
                """,
                userId, requestId, operation,
                senderId, recipientId, amount
        );

        return inserted == 1;
    }

    public void complete(
            UUID userId,
            UUID requestId,
            UUID transactionId
    ) {
        jdbc.update("""
                UPDATE wallet_operation_requests
                SET transaction_id = ?
                WHERE user_id = ? AND request_id = ?
                """,
                transactionId, userId, requestId
        );
    }
    public record ExistingOperation(
            String operation,
            UUID senderId,
            UUID recipientId,
            BigDecimal amount,
            UUID transactionId
    ) {}

    public java.util.Optional<ExistingOperation> find(
            UUID userId,
            UUID requestId
    ) {
        return jdbc.query("""
            SELECT operation, sender_id, recipient_id,
                   amount, transaction_id
            FROM wallet_operation_requests
            WHERE user_id = ? AND request_id = ?
            """,
                (rs, rowNum) -> new ExistingOperation(
                        rs.getString("operation"),
                        rs.getObject("sender_id", UUID.class),
                        rs.getObject("recipient_id", UUID.class),
                        rs.getBigDecimal("amount"),
                        rs.getObject("transaction_id", UUID.class)
                ),
                userId, requestId
        ).stream().findFirst();
    }
}