CREATE TABLE virtual_cards (
 id uuid PRIMARY KEY, user_id uuid NOT NULL REFERENCES app_users(id), wallet_id uuid NOT NULL REFERENCES wallets(id),
 label varchar(60) NOT NULL, last_four varchar(4) NOT NULL, frozen boolean NOT NULL DEFAULT false,
 daily_limit numeric(19,2) NOT NULL CHECK(daily_limit>0), created_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX cards_user_idx ON virtual_cards(user_id);
CREATE TABLE card_payments (
 id uuid PRIMARY KEY, user_id uuid NOT NULL REFERENCES app_users(id), card_id uuid NOT NULL REFERENCES virtual_cards(id),
 request_id uuid NOT NULL, merchant varchar(100) NOT NULL, category varchar(30) NOT NULL,
 currency varchar(3) NOT NULL, amount numeric(19,2) NOT NULL CHECK(amount>0), created_at timestamptz NOT NULL DEFAULT now(),
 UNIQUE(user_id,request_id)
);
CREATE INDEX card_payments_day_idx ON card_payments(card_id,created_at);
CREATE INDEX card_payments_user_idx ON card_payments(user_id,created_at DESC);
CREATE TABLE qr_requests (
 id uuid PRIMARY KEY, user_id uuid NOT NULL REFERENCES app_users(id), wallet_id uuid NOT NULL REFERENCES wallets(id),
 amount numeric(19,2) NOT NULL CHECK(amount>0), currency varchar(3) NOT NULL, expires_at timestamptz NOT NULL,
 paid_by uuid REFERENCES app_users(id), transaction_id uuid REFERENCES wallet_transactions(id),
 CHECK ((paid_by IS NULL) = (transaction_id IS NULL))
);
