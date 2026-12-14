package cn.bdqn.warehouse;

import cn.bdqn.sys.service.BusinessException;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import static cn.bdqn.warehouse.WarehouseData.*;

@Service
@RequiredArgsConstructor
public class WarehouseService {
    private static final BigDecimal MAX_QUANTITY = new BigDecimal("999999999999999.999");
    private static final RowMapper<Warehouse> WAREHOUSE = (r,n) ->
        new Warehouse(r.getLong("id"), r.getString("warehouse_code"), r.getString("warehouse_name"), r.getString("location"));
    private static final RowMapper<Product> PRODUCT = (r,n) -> new Product(r.getLong("id"),
        r.getString("sku"), r.getString("product_name"), r.getString("unit"), r.getBigDecimal("reorder_point"));
    private static final String STOCK_TABLES = " FROM smbms_stock s JOIN smbms_product p ON p.id=s.product_id"
        + " JOIN smbms_warehouse w ON w.id=s.warehouse_id";
    private static final String MOVEMENT_TABLES = " FROM smbms_stock_movement m JOIN smbms_product p ON p.id=m.product_id"
        + " JOIN smbms_warehouse w ON w.id=m.warehouse_id";
    private final JdbcTemplate jdbc;

    public boolean available() {
        return jdbc.queryForObject("""
            SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=DATABASE()
            AND table_name IN ('smbms_warehouse','smbms_product','smbms_stock','smbms_stock_movement')
            """, Integer.class) == 4;
    }

    public List<Warehouse> warehouses() {
        return jdbc.query("SELECT * FROM smbms_warehouse ORDER BY warehouse_code", WAREHOUSE);
    }

    public List<Product> products() {
        return jdbc.query("SELECT * FROM smbms_product ORDER BY sku", PRODUCT);
    }

    public Optional<Warehouse> warehouse(long id) {
        return jdbc.query("SELECT * FROM smbms_warehouse WHERE id=?", WAREHOUSE, id).stream().findFirst();
    }

    public Optional<Product> product(long id) {
        return jdbc.query("SELECT * FROM smbms_product WHERE id=?", PRODUCT, id).stream().findFirst();
    }

    public void saveWarehouse(Long id, WarehouseForm form) {
        try {
            if (id == null) {
                jdbc.update("INSERT INTO smbms_warehouse(warehouse_code,warehouse_name,location) VALUES (?,?,?)",
                    form.code().strip(), form.name().strip(), clean(form.location()));
            } else {
                requireExisting(jdbc.update("UPDATE smbms_warehouse SET warehouse_code=?, warehouse_name=?, location=? WHERE id=?",
                    form.code().strip(), form.name().strip(), clean(form.location()), id));
            }
        } catch (DuplicateKeyException e) {
            throw new BusinessException("仓库编码已存在");
        }
    }

    @Transactional
    public void saveProduct(Long id, ProductForm form) {
        try {
            if (id == null) {
                jdbc.update("INSERT INTO smbms_product(sku,product_name,unit,reorder_point) VALUES (?,?,?,?)",
                    form.code().strip(), form.name().strip(), form.unit().strip(), form.threshold());
            } else {
                Product previous = lockProduct(id);
                if (!previous.unit().equals(form.unit().strip()) && !jdbc.queryForList(
                        "SELECT id FROM smbms_stock_movement WHERE product_id=? LIMIT 1 FOR UPDATE", Long.class, id).isEmpty()) {
                    throw new BusinessException("已有出入库流水，不能更改计量单位；请新建商品档案");
                }
                jdbc.update("UPDATE smbms_product SET sku=?, product_name=?, unit=?, reorder_point=? WHERE id=?",
                    form.code().strip(), form.name().strip(), form.unit().strip(), form.threshold(), id);
            }
        } catch (DuplicateKeyException e) {
            throw new BusinessException("商品编码已存在");
        }
    }

    @Transactional
    public void record(MovementForm form, String actor) {
        Product product = lockProduct(form.productId());
        if (warehouse(form.warehouseId()).isEmpty()) throw new BusinessException("请选择有效仓库");
        long warehouse = form.warehouseId();
        long productId = product.id();
        if (form.direction() == Direction.IN) {
            jdbc.update("""
                INSERT INTO smbms_stock(warehouse_id,product_id,quantity) VALUES (?,?,0)
                ON DUPLICATE KEY UPDATE quantity=quantity
                """, warehouse, productId);
            if (jdbc.update("""
                UPDATE smbms_stock SET quantity=quantity+? WHERE warehouse_id=? AND product_id=? AND quantity<=?
                """, form.quantity(), warehouse, productId, MAX_QUANTITY.subtract(form.quantity())) != 1) {
                throw new BusinessException("入库后数量超出系统上限");
            }
        } else if (jdbc.update("""
            UPDATE smbms_stock SET quantity=quantity-? WHERE warehouse_id=? AND product_id=? AND quantity>=?
            """, form.quantity(), warehouse, productId, form.quantity()) != 1) {
            throw new BusinessException("可用库存不足，未登记出库");
        }
        var balance = jdbc.queryForObject("SELECT quantity FROM smbms_stock WHERE warehouse_id=? AND product_id=?",
            BigDecimal.class, warehouse, productId);
        try {
            jdbc.update("""
                INSERT INTO smbms_stock_movement(request_id,warehouse_id,product_id,direction,quantity,balance_after,unit,note,actor_code,occurred_at)
                VALUES (?,?,?,?,?,?,?,?,?,?)
                """, form.requestId().toString(), warehouse, productId, form.direction().name(), form.quantity(),
                balance, product.unit(), clean(form.note()), actor, LocalDateTime.now(ZoneOffset.UTC));
        } catch (DuplicateKeyException e) {
            throw new BusinessException("这张单据已经登记，请勿重复提交");
        }
    }

    public Page<Stock> stocks(String query, Long warehouse, boolean lowOnly, long current, long size) {
        var filters = filters(query, warehouse, "s.warehouse_id");
        if (lowOnly) filters.sql().append(" AND s.quantity<=p.reorder_point");
        return page("SELECT s.warehouse_id,w.warehouse_name,p.sku,p.product_name,p.unit,s.quantity,p.reorder_point,"
                + "s.quantity<=p.reorder_point AS low", STOCK_TABLES, filters, " ORDER BY w.warehouse_code,p.sku",
            (r,n) -> new Stock(r.getLong("warehouse_id"), r.getString("warehouse_name"), r.getString("sku"),
                r.getString("product_name"), r.getString("unit"), r.getBigDecimal("quantity"),
                r.getBigDecimal("reorder_point"), r.getBoolean("low")), current, size);
    }

    public Page<Movement> movements(String query, Long warehouse, Direction direction, long current, long size) {
        var filters = filters(query, warehouse, "m.warehouse_id");
        if (direction != null) {
            filters.sql().append(" AND m.direction=?");
            filters.args().add(direction.name());
        }
        return page("SELECT w.warehouse_name,p.sku,p.product_name,m.unit,m.direction,m.quantity,m.balance_after,"
                + "m.note,m.actor_code,m.occurred_at", MOVEMENT_TABLES, filters, " ORDER BY m.id DESC",
            (r,n) -> new Movement(r.getString("warehouse_name"), r.getString("sku"), r.getString("product_name"),
                r.getString("unit"), Direction.valueOf(r.getString("direction")), r.getBigDecimal("quantity"),
                r.getBigDecimal("balance_after"), r.getString("note"), r.getString("actor_code"),
                r.getObject("occurred_at", LocalDateTime.class)), current, size);
    }

    private Product lockProduct(long id) {
        return jdbc.query("SELECT * FROM smbms_product WHERE id=? FOR UPDATE", PRODUCT, id).stream().findFirst()
            .orElseThrow(() -> new BusinessException("商品不存在，请重新选择"));
    }

    private static String clean(String value) { return value == null ? "" : value.strip(); }

    private static void requireExisting(int affected) {
        if (affected == 0) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "仓库不存在");
    }

    private record Filters(StringBuilder sql, List<Object> args) {}

    private static Filters filters(String search, Long warehouse, String warehouseColumn) {
        var sql = new StringBuilder(" WHERE 1=1");
        var args = new ArrayList<Object>();
        if (warehouse != null) {
            sql.append(" AND ").append(warehouseColumn).append("=?");
            args.add(warehouse);
        }
        if (!clean(search).isEmpty()) {
            String pattern = "%" + clean(search).replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
            sql.append(" AND (p.sku LIKE ? ESCAPE '!' OR p.product_name LIKE ? ESCAPE '!')");
            args.add(pattern);
            args.add(pattern);
        }
        return new Filters(sql, args);
    }

    private <T> Page<T> page(String select, String tables, Filters filters, String order, RowMapper<T> mapper,
                            long current, long size) {
        String source = tables + filters.sql();
        long total = jdbc.queryForObject("SELECT COUNT(*)" + source, Long.class, filters.args().toArray());
        var page = new Page<T>(current, size, total);
        if (current <= page.getPages()) {
            var params = new ArrayList<>(filters.args());
            params.add(size);
            params.add((current - 1) * size);
            page.setRecords(jdbc.query(select + source + order + " LIMIT ? OFFSET ?", mapper, params.toArray()));
        }
        return page;
    }
}
