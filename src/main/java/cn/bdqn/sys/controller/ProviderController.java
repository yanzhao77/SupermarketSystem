package cn.bdqn.sys.controller;

import cn.bdqn.security.AccountPrincipal;
import cn.bdqn.sys.dto.Forms.ProviderForm;
import cn.bdqn.sys.dto.ListQuery;
import cn.bdqn.sys.service.BusinessException;
import cn.bdqn.sys.service.ProviderService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequiredArgsConstructor
@RequestMapping("/providers")
public class ProviderController {
    private final ProviderService providers;

    @GetMapping
    String list(@RequestParam(defaultValue = "") @Size(max = 100) String q,
                @RequestParam(defaultValue = "1") @Min(1) @Max(Integer.MAX_VALUE) long current,
                @RequestParam(defaultValue = "10") @Min(1) @Max(100) long size,
                Model model, HttpServletRequest req, HttpServletResponse res) {
        model.addAttribute("q", q);
        return Pages.listing("providers", providers.search(new ListQuery(q, current, size)), Map.of("q", q), model, req, res);
    }

    @GetMapping("/new")
    String create(Model model) {
        model.addAttribute("form", new ProviderForm(null, null, null, null, null, null, null));
        return "providers/form";
    }

    @GetMapping("/{id}/edit")
    String edit(@PathVariable long id, Model model) {
        model.addAttribute("id", id);
        model.addAttribute("form", providers.edit(id));
        return "providers/form";
    }

    @PostMapping({"", "/{id}"})
    String save(@PathVariable(required = false) Long id, @Valid @ModelAttribute("form") ProviderForm form,
                BindingResult result, @AuthenticationPrincipal AccountPrincipal actor, Model model,
                RedirectAttributes redirect) {
        if (!result.hasErrors()) {
            try {
                providers.save(id, form, actor.id());
                redirect.addFlashAttribute("notice", "供应商已保存。");
                return "redirect:/providers";
            } catch (BusinessException ex) { result.reject("business", ex.getMessage()); }
        }
        model.addAttribute("id", id);
        return "providers/form";
    }

    @PostMapping("/{id}/delete")
    String delete(@PathVariable long id, RedirectAttributes redirect) {
        try { providers.delete(id); redirect.addFlashAttribute("notice", "供应商已删除。"); }
        catch (BusinessException ex) { redirect.addFlashAttribute("warning", ex.getMessage()); }
        return "redirect:/providers";
    }
}
