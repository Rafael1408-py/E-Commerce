-- Etapa 4: pedidos, itens, histórico de status, movimentações de estoque e outbox transacional.
-- Snapshots (nome do produto, preço e endereço) preservam o histórico mesmo após edições/exclusões.

CREATE TABLE orders (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    order_number VARCHAR(30) NOT NULL UNIQUE,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    status VARCHAR(30) NOT NULL,
    subtotal NUMERIC(12, 2) NOT NULL CHECK (subtotal >= 0),
    shipping_cost NUMERIC(12, 2) NOT NULL DEFAULT 0 CHECK (shipping_cost >= 0),
    total NUMERIC(12, 2) NOT NULL CHECK (total >= 0),
    total_items INTEGER NOT NULL CHECK (total_items > 0),
    ship_label VARCHAR(50) NOT NULL,
    ship_street VARCHAR(255) NOT NULL,
    ship_number VARCHAR(20) NOT NULL,
    ship_complement VARCHAR(100),
    ship_district VARCHAR(100) NOT NULL,
    ship_city VARCHAR(100) NOT NULL,
    ship_state VARCHAR(2) NOT NULL,
    ship_zip_code VARCHAR(20) NOT NULL,
    idempotency_key VARCHAR(100) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now(),
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now(),
    CONSTRAINT uq_orders_user_idempotency UNIQUE (user_id, idempotency_key),
    CONSTRAINT chk_orders_status CHECK (status IN
        ('PENDING_PAYMENT', 'PAID', 'SHIPPED', 'DELIVERED', 'PAYMENT_FAILED', 'CANCELLED')),
    CONSTRAINT chk_orders_total CHECK (total = subtotal + shipping_cost)
);

CREATE TABLE order_items (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    order_id UUID NOT NULL REFERENCES orders(id) ON DELETE CASCADE,
    product_id UUID REFERENCES products(id) ON DELETE SET NULL,
    product_name VARCHAR(150) NOT NULL,
    unit_price NUMERIC(12, 2) NOT NULL CHECK (unit_price >= 0),
    quantity INTEGER NOT NULL CHECK (quantity > 0),
    line_total NUMERIC(12, 2) NOT NULL CHECK (line_total >= 0),
    CONSTRAINT chk_order_items_line_total CHECK (line_total = unit_price * quantity)
);

CREATE TABLE order_status_history (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    order_id UUID NOT NULL REFERENCES orders(id) ON DELETE CASCADE,
    from_status VARCHAR(30),
    to_status VARCHAR(30) NOT NULL,
    reason VARCHAR(255),
    changed_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now(),
    CONSTRAINT chk_order_status_history_from CHECK (from_status IS NULL OR from_status IN
        ('PENDING_PAYMENT', 'PAID', 'SHIPPED', 'DELIVERED', 'PAYMENT_FAILED', 'CANCELLED')),
    CONSTRAINT chk_order_status_history_to CHECK (to_status IN
        ('PENDING_PAYMENT', 'PAID', 'SHIPPED', 'DELIVERED', 'PAYMENT_FAILED', 'CANCELLED'))
);

-- quantity é positiva para RESERVE/RELEASE/COMMIT e assinada para ADJUST (entrada/saída manual).
CREATE TABLE stock_movements (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    product_id UUID REFERENCES products(id) ON DELETE SET NULL,
    order_id UUID REFERENCES orders(id) ON DELETE SET NULL,
    type VARCHAR(20) NOT NULL,
    quantity INTEGER NOT NULL CHECK (quantity <> 0),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now(),
    CONSTRAINT chk_stock_movements_type CHECK (type IN ('RESERVE', 'RELEASE', 'COMMIT', 'ADJUST'))
);

CREATE TABLE outbox_events (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    aggregate_type VARCHAR(50) NOT NULL,
    aggregate_id VARCHAR(100) NOT NULL,
    event_type VARCHAR(100) NOT NULL,
    routing_key VARCHAR(100) NOT NULL,
    payload JSONB NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    attempts INTEGER NOT NULL DEFAULT 0 CHECK (attempts >= 0),
    last_error VARCHAR(500),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now(),
    published_at TIMESTAMP WITH TIME ZONE,
    CONSTRAINT chk_outbox_events_status CHECK (status IN ('PENDING', 'PUBLISHED', 'FAILED'))
);

-- Consumidores idempotentes (Etapa 5 em diante): mesma mensagem + consumidor só é processada uma vez.
CREATE TABLE processed_messages (
    message_id UUID NOT NULL,
    consumer VARCHAR(100) NOT NULL,
    processed_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now(),
    PRIMARY KEY (message_id, consumer)
);

CREATE INDEX idx_orders_user_created ON orders (user_id, created_at DESC);
CREATE INDEX idx_orders_status_created ON orders (status, created_at);
CREATE INDEX idx_order_items_order_id ON order_items (order_id);
CREATE INDEX idx_order_items_product_id ON order_items (product_id);
CREATE INDEX idx_order_status_history_order_id ON order_status_history (order_id);
CREATE INDEX idx_stock_movements_product_id ON stock_movements (product_id);
CREATE INDEX idx_stock_movements_order_id ON stock_movements (order_id);
CREATE INDEX idx_outbox_events_status_created ON outbox_events (status, created_at);

COMMENT ON TABLE orders IS 'Pedidos com snapshot do endereço e idempotência por usuário';
COMMENT ON TABLE order_items IS 'Itens do pedido com snapshot de nome e preço do produto';
COMMENT ON TABLE order_status_history IS 'Histórico de transições de status do pedido';
COMMENT ON TABLE stock_movements IS 'Reservas, liberações, baixas e ajustes de estoque';
COMMENT ON TABLE outbox_events IS 'Eventos gravados na mesma transação do agregado e publicados no RabbitMQ';
COMMENT ON TABLE processed_messages IS 'Controle de idempotência dos consumidores de mensagens';
