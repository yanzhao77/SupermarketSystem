package cn.bdqn.warehouse;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.stream.IntStream;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class OperationsDashboard {
    private final JdbcTemplate jdbc;
    private final WarehouseService warehouse;

    public record DailyOrder(LocalDate date, long count) {}
    public record Trend(List<DailyOrder> days, long max, LocalDate start, LocalDate end, boolean hasOrders) {
        public String barHeight(long count) {
            return BigDecimal.valueOf(count).multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(max), 4, java.math.RoundingMode.HALF_UP).toPlainString() + "%";
        }
    }
    public record Summary(long orders, long unpaid, long suppliers, BigDecimal orderValue, boolean warehouseReady,
                          long warehouses, long products, long lowStock, Trend trend) {}

    @Transactional(readOnly = true)
    public Summary summarize() {
        var totals = jdbc.queryForObject("""
            SELECT COUNT(*) AS orders, COUNT(CASE WHEN isPayment=1 THEN 1 END) AS unpaid,
                   COALESCE(SUM(totalPrice),0) AS order_value, (SELECT COUNT(*) FROM smbms_provider) AS suppliers
              FROM smbms_bill
            """, (r,n) -> new Summary(r.getLong("orders"), r.getLong("unpaid"), r.getLong("suppliers"),
                    r.getBigDecimal("order_value"), false, 0, 0, 0, null));
        boolean ready = warehouse.available();
        long warehouses = ready ? count("SELECT COUNT(*) FROM smbms_warehouse") : 0;
        long products = ready ? count("SELECT COUNT(*) FROM smbms_product") : 0;
        long lowStock = ready ? count("""
            SELECT COUNT(*) FROM smbms_stock s JOIN smbms_product p ON s.product_id=p.id WHERE s.quantity<=p.reorder_point
            """) : 0;
        return new Summary(totals.orders(), totals.unpaid(), totals.suppliers(), totals.orderValue(), ready,
                warehouses, products, lowStock, trend(LocalDate.now(ZoneOffset.UTC)));
    }

    Trend trend(LocalDate today) {
        LocalDate start = today.minusDays(6);
        var counts = jdbc.query("""
            SELECT DATE(creationDate) AS day, COUNT(*) AS orders FROM smbms_bill
            WHERE creationDate>=? AND creationDate<? GROUP BY DATE(creationDate)
            """, r -> {
                var result = new java.util.HashMap<LocalDate,Long>();
                while (r.next()) result.put(r.getObject("day", LocalDate.class), r.getLong("orders"));
                return result;
            }, start.atStartOfDay(), today.plusDays(1).atStartOfDay());
        var days = IntStream.range(0, 7).mapToObj(i -> {
            LocalDate date = start.plusDays(i);
            return new DailyOrder(date, counts.getOrDefault(date, 0L));
        }).toList();
        long max = days.stream().mapToLong(DailyOrder::count).max().orElse(0);
        return new Trend(days, Math.max(1L, max), start, today, max > 0);
    }

    private long count(String sql) { return jdbc.queryForObject(sql, Long.class); }
}
