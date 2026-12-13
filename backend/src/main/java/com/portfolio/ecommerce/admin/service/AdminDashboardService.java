package com.portfolio.ecommerce.admin.service;

import com.portfolio.ecommerce.admin.dto.DailyRevenueResponse;
import com.portfolio.ecommerce.admin.dto.DashboardResponse;
import com.portfolio.ecommerce.admin.dto.OrderStatusCountResponse;
import com.portfolio.ecommerce.admin.dto.TopProductResponse;
import com.portfolio.ecommerce.admin.mapper.AdminOrderMapper;
import com.portfolio.ecommerce.admin.repository.AdminDashboardRepository;
import com.portfolio.ecommerce.config.CacheConfig;
import com.portfolio.ecommerce.order.entity.OrderStatus;
import com.portfolio.ecommerce.order.repository.OrderRepository;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Indicadores de vendas do painel, com cache de 5 minutos por período. */
@Service
public class AdminDashboardService {

    private static final int MIN_DAYS = 1;
    private static final int MAX_DAYS = 365;

    private final AdminDashboardRepository dashboardRepository;
    private final OrderRepository orderRepository;
    private final AdminOrderMapper adminOrderMapper;
    private final Clock clock;

    public AdminDashboardService(AdminDashboardRepository dashboardRepository,
                                 OrderRepository orderRepository,
                                 AdminOrderMapper adminOrderMapper,
                                 Clock clock) {
        this.dashboardRepository = dashboardRepository;
        this.orderRepository = orderRepository;
        this.adminOrderMapper = adminOrderMapper;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    @Cacheable(cacheNames = CacheConfig.DASHBOARD, key = "#days")
    public DashboardResponse get(int days) {
        int period = Math.min(Math.max(days, MIN_DAYS), MAX_DAYS);
        Instant since = clock.instant().minus(period, ChronoUnit.DAYS);

        AdminDashboardRepository.OrderTotals totals = dashboardRepository.totals(since);
        BigDecimal averageTicket = totals.paidOrders() == 0
                ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                : totals.revenue().divide(BigDecimal.valueOf(totals.paidOrders()), 2, RoundingMode.HALF_UP);

        return new DashboardResponse(
                period,
                totals.revenue(),
                totals.totalOrders(),
                totals.paidOrders(),
                averageTicket,
                statusCounts(since),
                dashboardRepository.revenueByDay(since).stream()
                        .map(row -> new DailyRevenueResponse(row.day(), row.revenue(), row.orders()))
                        .toList(),
                dashboardRepository.topProducts(since).stream()
                        .map(row -> new TopProductResponse(row.productName(), row.quantity(), row.revenue()))
                        .toList(),
                orderRepository.findTop5ByOrderByCreatedAtDesc().stream()
                        .map(adminOrderMapper::toSummary)
                        .toList());
    }

    private List<OrderStatusCountResponse> statusCounts(Instant since) {
        Map<OrderStatus, Long> counts = new EnumMap<>(OrderStatus.class);
        dashboardRepository.countsByStatus(since)
                .forEach(row -> counts.put(row.status(), row.count()));
        return Arrays.stream(OrderStatus.values())
                .map(status -> new OrderStatusCountResponse(status, counts.getOrDefault(status, 0L)))
                .toList();
    }
}
