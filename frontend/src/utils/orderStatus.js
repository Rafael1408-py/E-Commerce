/** Rótulos e regras de apresentação dos status de pedido espelham o backend. */
export const ORDER_STATUS = {
  PENDING_PAYMENT: { label: 'Aguardando pagamento', tone: 'pending' },
  PAID: { label: 'Pago', tone: 'paid' },
  SHIPPED: { label: 'Enviado', tone: 'shipped' },
  DELIVERED: { label: 'Entregue', tone: 'delivered' },
  PAYMENT_FAILED: { label: 'Pagamento recusado', tone: 'failed' },
  CANCELLED: { label: 'Cancelado', tone: 'cancelled' },
}

export function statusInfo(status) {
  return ORDER_STATUS[status] ?? { label: status, tone: 'pending' }
}

export function isCancellable(status) {
  return status === 'PENDING_PAYMENT' || status === 'PAID'
}

const dateFormatter = new Intl.DateTimeFormat('pt-BR', {
  dateStyle: 'short',
  timeStyle: 'short',
})

export function formatDateTime(value) {
  if (!value) {
    return '—'
  }
  return dateFormatter.format(new Date(value))
}
