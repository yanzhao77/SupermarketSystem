package cn.bdqn.sys.controller;

import cn.bdqn.security.AccountPrincipal;
import cn.bdqn.sys.service.BusinessException;
import cn.bdqn.warehouse.WarehouseService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import static cn.bdqn.warehouse.WarehouseData.*;

@Controller
@RequiredArgsConstructor
@RequestMapping("/warehouse")
public class WarehouseController {
    private final WarehouseService warehouse;

    @GetMapping
    String list(@RequestParam(defaultValue="") @Size(max=100) String q,
                @RequestParam(required=false) @Positive Long warehouseId,
                @RequestParam(defaultValue="false") boolean low,
                @RequestParam(defaultValue="1") @Min(1) @Max(Integer.MAX_VALUE) long current,
                @RequestParam(defaultValue="10") @Min(1) @Max(100) long size,
                Model model, HttpServletRequest req, HttpServletResponse res) {
        if (!ready(model)) return "warehouse/setup";
        model.addAttribute("warehouses", warehouse.warehouses());
        model.addAttribute("q", q);
        model.addAttribute("warehouseId", warehouseId);
        model.addAttribute("low", low);
        var filters = filters(q, warehouseId);
        filters.put("low", low);
        return Pages.listing("warehouse", "warehouse", warehouse.stocks(q, warehouseId, low, current, size), filters, model, req, res);
    }

    @GetMapping("/movements")
    String movements(@RequestParam(defaultValue="") @Size(max=100) String q,
                     @RequestParam(required=false) @Positive Long warehouseId,
                     @RequestParam(required=false) Direction direction,
                     @RequestParam(defaultValue="1") @Min(1) @Max(Integer.MAX_VALUE) long current,
                     @RequestParam(defaultValue="10") @Min(1) @Max(100) long size,
                     Model model, HttpServletRequest req, HttpServletResponse res) {
        if (!ready(model)) return "warehouse/setup";
        model.addAttribute("warehouses", warehouse.warehouses());
        model.addAttribute("q", q);
        model.addAttribute("warehouseId", warehouseId);
        model.addAttribute("direction", direction);
        var filters = filters(q, warehouseId);
        filters.put("direction", direction);
        return Pages.listing("warehouse/movements", "warehouse/movements", warehouse.movements(q, warehouseId, direction, current, size), filters, model, req, res);
    }

    @GetMapping("/catalog")
    String catalog(@RequestParam(required=false) @Positive Long editWarehouse,
                   @RequestParam(required=false) @Positive Long editProduct, Model model) {
        if (!ready(model)) return "warehouse/setup";
        var location = editWarehouse == null ? null : warehouse.warehouse(editWarehouse).orElseThrow(WarehouseController::notFound);
        var product = editProduct == null ? null : warehouse.product(editProduct).orElseThrow(WarehouseController::notFound);
        model.addAttribute("warehouseForm", location == null ? new WarehouseForm(null,null,null)
            : new WarehouseForm(location.code(), location.name(), location.location()));
        model.addAttribute("productForm", product == null ? new ProductForm(null,null,null,BigDecimal.ZERO)
            : new ProductForm(product.code(), product.name(), product.unit(), product.threshold()));
        model.addAttribute("editWarehouse", editWarehouse);
        model.addAttribute("editProduct", editProduct);
        return catalogView(model);
    }

    @PostMapping("/locations")
    String saveWarehouse(@RequestParam(required=false) @Positive Long id,
                         @Valid @ModelAttribute("warehouseForm") WarehouseForm form, BindingResult result,
                         Model model, RedirectAttributes redirect) {
        requireSchema();
        if (!result.hasErrors()) {
            try {
                warehouse.saveWarehouse(id, form);
                redirect.addFlashAttribute("notice", "仓库档案已保存");
                return "redirect:/warehouse/catalog";
            } catch (BusinessException e) { result.reject("warehouse.invalid", e.getMessage()); }
        }
        model.addAttribute("editWarehouse", id);
        model.addAttribute("productForm", new ProductForm(null,null,null,BigDecimal.ZERO));
        return catalogView(model);
    }

    @PostMapping("/products")
    String saveProduct(@RequestParam(required=false) @Positive Long id,
                       @Valid @ModelAttribute("productForm") ProductForm form, BindingResult result,
                       Model model, RedirectAttributes redirect) {
        requireSchema();
        if (!result.hasErrors()) {
            try {
                warehouse.saveProduct(id, form);
                redirect.addFlashAttribute("notice", "商品档案已保存");
                return "redirect:/warehouse/catalog";
            } catch (BusinessException e) { result.reject("warehouse.invalid", e.getMessage()); }
        }
        model.addAttribute("editProduct", id);
        model.addAttribute("warehouseForm", new WarehouseForm(null,null,null));
        return catalogView(model);
    }

    @GetMapping("/movements/new")
    String newMovement(@RequestParam(defaultValue="IN") Direction direction, Model model) {
        if (!ready(model)) return "warehouse/setup";
        model.addAttribute("form", new MovementForm(null,null,direction,null,null, UUID.randomUUID()));
        return movementView(model);
    }

    @PostMapping("/movements")
    String record(@Valid @ModelAttribute("form") MovementForm form, BindingResult result,
                  @AuthenticationPrincipal AccountPrincipal actor, Model model, RedirectAttributes redirect) {
        requireSchema();
        if (!result.hasErrors()) {
            try {
                warehouse.record(form, actor.getUsername());
                redirect.addFlashAttribute("notice", "出入库已登记，库存已更新");
                return "redirect:/warehouse/movements";
            } catch (BusinessException e) { result.reject("warehouse.invalid", e.getMessage()); }
        }
        return movementView(model);
    }

    private boolean ready(Model model) {
        if (warehouse.available()) return true;
        model.addAttribute("migration", "db/migrations/003-warehouse.sql");
        return false;
    }

    private void requireSchema() {
        if (!warehouse.available()) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "请先执行仓库数据库迁移");
    }

    private String catalogView(Model model) {
        model.addAttribute("warehouses", warehouse.warehouses());
        model.addAttribute("products", warehouse.products());
        return "warehouse/catalog";
    }

    private String movementView(Model model) {
        model.addAttribute("warehouses", warehouse.warehouses());
        model.addAttribute("products", warehouse.products());
        return "warehouse/movement-form";
    }

    private static LinkedHashMap<String,Object> filters(String q, Long warehouseId) {
        var filters = new LinkedHashMap<String,Object>();
        filters.put("q", q);
        filters.put("warehouseId", warehouseId);
        return filters;
    }

    private static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "档案不存在");
    }
}
