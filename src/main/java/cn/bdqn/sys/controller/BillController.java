package cn.bdqn.sys.controller;

import cn.bdqn.security.AccountPrincipal;
import cn.bdqn.sys.dto.Forms.BillForm;
import cn.bdqn.sys.dto.ListQuery;
import cn.bdqn.sys.service.BillService;
import cn.bdqn.sys.service.BusinessException;
import cn.bdqn.sys.service.ProviderService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.util.LinkedHashMap;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequiredArgsConstructor
@RequestMapping("/bills")
public class BillController {
    private final BillService bills;
    private final ProviderService providers;

    @GetMapping
    String list(@RequestParam(defaultValue = "") @Size(max = 100) String q,
                @RequestParam(required = false) @Min(1) Long providerId,
                @RequestParam(required = false) @Min(1) @Max(2) Integer payment,
                @RequestParam(defaultValue = "1") @Min(1) @Max(Integer.MAX_VALUE) long current,
                @RequestParam(defaultValue = "10") @Min(1) @Max(100) long size,
                Model model, HttpServletRequest req, HttpServletResponse res) {
        model.addAttribute("q", q);
        model.addAttribute("providerId", providerId);
        model.addAttribute("payment", payment);
        model.addAttribute("providers", providers.choices());
        var filters = new LinkedHashMap<String, Object>();
        filters.put("q", q);
        filters.put("providerId", providerId);
        filters.put("payment", payment);
        return Pages.listing("bills", bills.search(new ListQuery(q, current, size), providerId, payment), filters, model, req, res);
    }

    @GetMapping("/new")
    String create(Model model) {
        model.addAttribute("form", new BillForm(null, null, null, null, null, null, 1, null));
        return formView(null, model);
    }

    @GetMapping("/{id}/edit")
    String edit(@PathVariable long id, Model model) {
        model.addAttribute("form", bills.edit(id));
        return formView(id, model);
    }

    @PostMapping({"", "/{id}"})
    String save(@PathVariable(required = false) Long id, @Valid @ModelAttribute("form") BillForm form,
                BindingResult result, @AuthenticationPrincipal AccountPrincipal actor, Model model,
                RedirectAttributes redirect) {
        if (!result.hasErrors()) {
            try {
                bills.save(id, form, actor.id());
                redirect.addFlashAttribute("notice", "订单已保存。");
                return "redirect:/bills";
            } catch (BusinessException ex) { result.reject("business", ex.getMessage()); }
        }
        return formView(id, model);
    }

    @PostMapping("/{id}/delete")
    String delete(@PathVariable long id, RedirectAttributes redirect) {
        bills.delete(id);
        redirect.addFlashAttribute("notice", "订单已删除。");
        return "redirect:/bills";
    }

    private String formView(Long id, Model model) {
        model.addAttribute("id", id);
        model.addAttribute("providers", providers.choices());
        return "bills/form";
    }
}
