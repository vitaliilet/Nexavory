CREATE TABLE crypto_positions (
    user_id uuid NOT NULL REFERENCES app_users(id),
    coin_id varchar(40) NOT NULL,
    quantity numeric(28,8) NOT NULL CHECK (quantity >= 0),
    cost_basis numeric(28,8) NOT NULL CHECK (cost_basis >= 0),
    PRIMARY KEY (user_id, coin_id)
);
CREATE TABLE crypto_trades (
    id uuid PRIMARY KEY,
    user_id uuid NOT NULL REFERENCES app_users(id),
    wallet_id uuid NOT NULL REFERENCES wallets(id),
    coin_id varchar(40) NOT NULL,
    side varchar(4) NOT NULL CHECK (side IN ('BUY','SELL')),
    quantity numeric(28,8) NOT NULL CHECK (quantity > 0),
    price numeric(28,12) NOT NULL CHECK (price > 0),
    usd_amount numeric(19,2) NOT NULL CHECK (usd_amount > 0),
    realized_pnl numeric(28,8) NOT NULL,
    created_at timestamptz NOT NULL
);
CREATE INDEX crypto_trades_user_idx ON crypto_trades(user_id, created_at DESC, id DESC);
