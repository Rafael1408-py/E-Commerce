package com.portfolio.ecommerce.admin.dto;

import java.math.BigDecimal;
import java.util.List;

/** Indicadores de vendas do período, servidos pelo cache de curta duração. */
public record DashboardResponse(
        int periodDays,
        BigDecimal totalRevenue,
        long totalOrders,
        long paidOrders,
        BigDecimal averageTicket,
        List<OrderStatusCountResponse> ordersByStatus,
        List<DailyRevenueResponse> revenueByDay,
        List<TopProductResponse> topProducts,
        List<AdminOrderSummaryResponse> recentOrders
) {
}
