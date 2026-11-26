CREATE TABLE wallet_operation_requests (
                                           user_id UUID NOT NULL REFERENCES app_users(id),
                                           request_id UUID NOT NULL,
                                           operation VARCHAR(16) NOT NULL,
                                           sender_id UUID,
                                           recipient_id UUID NOT NULL,
                                           amount NUMERIC(19,2) NOT NULL,
                                           transaction_id UUID REFERENCES wallet_transactions(id),
                                           created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
                                           PRIMARY KEY (user_id, request_id)
);