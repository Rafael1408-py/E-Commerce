package com.portfolio.ecommerce.admin.repository;

import com.portfolio.ecommerce.order.entity.OrderStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Consultas agregadas do dashboard. Usa SQL direto porque os indicadores são somas/agrupamentos
 * que não precisam carregar entidades; todas as consultas filtram pelo início do período.
 */
@Repository
public class AdminDashboardRepository {

    private static final String PAID_STATUSES = "('PAID', 'SHIPPED', 'DELIVERED')";

    private final JdbcTemplate jdbcTemplate;

    public AdminDashboardRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public OrderTotals totals(Instant since) {
        return jdbcTemplate.queryForObject("""
                        SELECT COUNT(*) AS total_orders,
                               COUNT(*) FILTER (WHERE status IN %s) AS paid_orders,
                               COALESCE(SUM(total) FILTER (WHERE status IN %s), 0) AS revenue
                        FROM orders
                        WHERE created_at >= ?
                        """.formatted(PAID_STATUSES, PAID_STATUSES),
                (rs, rowNum) -> new OrderTotals(
                        rs.getLong("total_orders"),
                        rs.getLong("paid_orders"),
                        rs.getBigDecimal("revenue")),
                Timestamp.from(since));
    }

    public List<StatusCount> countsByStatus(Instant since) {
        return jdbcTemplate.query("""
                        SELECT status, COUNT(*) AS total
                        FROM orders
                        WHERE created_at >= ?
                        GROUP BY status
                        """,
                (rs, rowNum) -> new StatusCount(
                        OrderStatus.valueOf(rs.getString("status")),
                        rs.getLong("total")),
                Timestamp.from(since));
    }

    public List<DailyRevenue> revenueByDay(Instant since) {
        return jdbcTemplate.query("""
                        SELECT (created_at AT TIME ZONE 'UTC')::date AS day,
                               SUM(total) AS revenue,
                               COUNT(*) AS orders
                        FROM orders
                        WHERE status IN %s AND created_at >= ?
                        GROUP BY day
                        ORDER BY day
                        """.formatted(PAID_STATUSES),
                (rs, rowNum) -> new DailyRevenue(
                        rs.getObject("day", LocalDate.class),
                        rs.getBigDecimal("revenue"),
                        rs.getLong("orders")),
                Timestamp.from(since));
    }

    public List<TopProduct> topProducts(Instant since) {
        return jdbcTemplate.query("""
                        SELECT oi.product_name,
                               SUM(oi.quantity) AS quantity,
                               SUM(oi.line_total) AS revenue
                        FROM order_items oi
                        JOIN orders o ON o.id = oi.order_id
                        WHERE o.status IN %s AND o.created_at >= ?
                        GROUP BY oi.product_name
                        ORDER BY revenue DESC
                        LIMIT 5
                        """.formatted(PAID_STATUSES),
                (rs, rowNum) -> new TopProduct(
                        rs.getString("product_name"),
                        rs.getLong("quantity"),
                        rs.getBigDecimal("revenue")),
                Timestamp.from(since));
    }

    public record OrderTotals(long totalOrders, long paidOrders, BigDecimal revenue) {
    }

    public record StatusCount(OrderStatus status, long count) {
    }

    public record DailyRevenue(LocalDate day, BigDecimal revenue, long orders) {
    }

    public record TopProduct(String productName, long quantity, BigDecimal revenue) {
    }
}
