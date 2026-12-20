CREATE TABLE IF NOT EXISTS completed_orders
(
    order_id      UInt64,
    completed_at  DateTime64(3, 'UTC'),
    business_date Date,
    total         Decimal(12, 2),
    loaded_at     DateTime64(3, 'UTC') DEFAULT now64(3)
)
ENGINE = ReplacingMergeTree(loaded_at)
ORDER BY order_id
