CREATE TABLE app_users (
 id uuid PRIMARY KEY, email varchar(254) NOT NULL UNIQUE,
 password_hash varchar(100) NOT NULL, created_at timestamptz NOT NULL
);
CREATE TABLE wallets (
 id uuid PRIMARY KEY, user_id uuid NOT NULL REFERENCES app_users(id),
 currency varchar(3) NOT NULL CHECK (currency IN ('USD','EUR','UAH')),
 balance numeric(19,2) NOT NULL CHECK (balance >= 0), UNIQUE(user_id,currency)
);
CREATE TABLE wallet_transactions (
 id uuid PRIMARY KEY, sender_id uuid REFERENCES wallets(id), recipient_id uuid NOT NULL REFERENCES wallets(id),
 amount numeric(19,2) NOT NULL CHECK (amount > 0), currency varchar(3) NOT NULL,
 kind varchar(16) NOT NULL CHECK (kind IN ('DEPOSIT','TRANSFER')), created_at timestamptz NOT NULL,
 CHECK (sender_id IS NULL OR sender_id <> recipient_id),
 CHECK ((kind='DEPOSIT' AND sender_id IS NULL) OR (kind='TRANSFER' AND sender_id IS NOT NULL))
);
CREATE INDEX tx_sender_idx ON wallet_transactions(sender_id, created_at DESC);
CREATE INDEX tx_recipient_idx ON wallet_transactions(recipient_id, created_at DESC);
CREATE TABLE refresh_tokens (
 token_hash varchar(64) PRIMARY KEY, user_id uuid NOT NULL REFERENCES app_users(id), expires_at timestamptz NOT NULL
);
