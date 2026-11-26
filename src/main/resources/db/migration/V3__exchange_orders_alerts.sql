CREATE TABLE currency_exchanges (
 id uuid PRIMARY KEY, user_id uuid NOT NULL REFERENCES app_users(id),
 from_wallet uuid NOT NULL REFERENCES wallets(id), to_wallet uuid NOT NULL REFERENCES wallets(id),
 from_currency varchar(3) NOT NULL, to_currency varchar(3) NOT NULL,
 amount numeric(19,2) NOT NULL CHECK(amount>0), received numeric(19,2) NOT NULL CHECK(received>0),
 rate numeric(24,12) NOT NULL CHECK(rate>0), rate_date date NOT NULL, created_at timestamptz NOT NULL
);
CREATE TABLE limit_orders (
 id uuid PRIMARY KEY, user_id uuid NOT NULL REFERENCES app_users(id), wallet_id uuid NOT NULL REFERENCES wallets(id),
 coin_id varchar(40) NOT NULL, side varchar(4) NOT NULL CHECK(side IN ('BUY','SELL')),
 amount numeric(28,8) NOT NULL CHECK(amount>0), target_price numeric(28,12) NOT NULL CHECK(target_price>0),
 status varchar(12) NOT NULL CHECK(status IN ('OPEN','FILLED','CANCELLED','REJECTED')),
 created_at timestamptz NOT NULL DEFAULT now(), trade_id uuid REFERENCES crypto_trades(id), reason varchar(200)
);
CREATE TABLE price_alerts (
 id uuid PRIMARY KEY, user_id uuid NOT NULL REFERENCES app_users(id), coin_id varchar(40) NOT NULL,
 direction varchar(5) NOT NULL CHECK(direction IN ('ABOVE','BELOW')), target_price numeric(28,12) NOT NULL CHECK(target_price>0),
 status varchar(12) NOT NULL CHECK(status IN ('OPEN','TRIGGERED','CANCELLED')), created_at timestamptz NOT NULL DEFAULT now()
);
CREATE TABLE notifications (
 id uuid PRIMARY KEY, user_id uuid NOT NULL REFERENCES app_users(id), kind varchar(40) NOT NULL,
 message varchar(500) NOT NULL, created_at timestamptz NOT NULL DEFAULT now(), read_at timestamptz
);
CREATE INDEX exchanges_user_idx ON currency_exchanges(user_id,created_at DESC);
CREATE INDEX orders_open_idx ON limit_orders(created_at) WHERE status='OPEN';
CREATE INDEX alerts_open_idx ON price_alerts(created_at) WHERE status='OPEN';
CREATE INDEX notifications_user_idx ON notifications(user_id,created_at DESC);
