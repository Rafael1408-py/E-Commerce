package com.portfolio.ecommerce.admin.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Receita confirmada e número de pedidos pagos em um dia (UTC). */
public record DailyRevenueResponse(
        LocalDate day,
        BigDecimal revenue,
        long orders
) {
}
