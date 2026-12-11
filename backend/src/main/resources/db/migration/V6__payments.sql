-- Etapa 5: tentativas de pagamento processadas pelo gateway simulado.
-- Uma linha por cobrança efetivamente respondida (aprovada ou recusada); falhas transitórias
-- do gateway não geram registro e são reprocessadas pelo listener até a DLQ.

CREATE TABLE payments (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    order_id UUID NOT NULL REFERENCES orders(id) ON DELETE CASCADE,
    provider VARCHAR(50) NOT NULL,
    provider_reference VARCHAR(100) NOT NULL,
    status VARCHAR(20) NOT NULL,
    amount NUMERIC(12, 2) NOT NULL CHECK (amount >= 0),
    failure_reason VARCHAR(255),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now(),
    CONSTRAINT chk_payments_status CHECK (status IN ('APPROVED', 'DECLINED')),
    CONSTRAINT uq_payments_order_id UNIQUE (order_id)
);

COMMENT ON TABLE payments IS 'Resultado de cada cobrança no gateway (simulado nesta etapa)';
COMMENT ON COLUMN payments.provider_reference IS 'Referência do provedor para conciliação e suporte';
