package cn.bdqn.sys.controller;

import cn.bdqn.security.AccountPrincipal;
import cn.bdqn.sys.dto.Forms.ResetForm;
import cn.bdqn.sys.dto.Forms.UserForm;
import cn.bdqn.sys.service.BusinessException;
import cn.bdqn.sys.service.UserService;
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
public class UserController {
    private final UserService users;

    @GetMapping("/users")
    String list(@RequestParam(defaultValue = "") @Size(max = 100) String userName,
                @RequestParam(defaultValue = "0") @Min(0) long userRole,
                @RequestParam(defaultValue = "1") @Min(1) @Max(Integer.MAX_VALUE) long current,
                @RequestParam(defaultValue = "10") @Min(1) @Max(100) long size,
                Model model, HttpServletRequest req, HttpServletResponse res) {
        model.addAttribute("userName", userName);
        model.addAttribute("userRole", userRole);
        model.addAttribute("roles", users.roles());
        return Pages.listing("users", users.search(userName, userRole, current, size),
                Map.of("userName", userName, "userRole", userRole), model, req, res);
    }

    @GetMapping({"/queryuser", "/sys/userrole/FuzzySearchUser"})
    String legacy(@RequestParam Map<String, String> parameters, RedirectAttributes redirect) {
        forward(parameters, redirect, "userName", "userName");
        forward(parameters, redirect, "userRole", "roleId");
        forward(parameters, redirect, "current", "pageIndex");
        forward(parameters, redirect, "size", "size");
        return "redirect:/users";
    }

    private void forward(Map<String, String> parameters, RedirectAttributes redirect, String key, String old) {
        String value = parameters.getOrDefault(key, parameters.get(old));
        if (value != null) redirect.addAttribute(key, value);
    }

    @GetMapping("/users/new")
    String create(Model model) {
        model.addAttribute("form", new UserForm(null, null, null, null, null, null, null));
        return formView(null, model);
    }

    @GetMapping("/users/{id}/edit")
    String edit(@PathVariable long id, Model model) {
        model.addAttribute("form", users.edit(id));
        return formView(id, model);
    }

    @PostMapping({"/users", "/users/{id}"})
    String save(@PathVariable(required = false) Long id, @Valid @ModelAttribute("form") UserForm form,
                BindingResult result, @AuthenticationPrincipal AccountPrincipal actor, Model model,
                RedirectAttributes redirect) {
        if (!result.hasErrors()) {
            try {
                users.save(id, form, actor.id());
                redirect.addFlashAttribute("notice", id == null ? "用户已创建；请为账号设置密码。" : "用户已更新。");
                return "redirect:/users";
            } catch (BusinessException ex) { result.reject("business", ex.getMessage()); }
        }
        return formView(id, model);
    }

    @PostMapping("/users/{id}/delete")
    String delete(@PathVariable long id, @AuthenticationPrincipal AccountPrincipal actor, RedirectAttributes redirect) {
        try { users.delete(id, actor.id()); redirect.addFlashAttribute("notice", "用户已删除。"); }
        catch (BusinessException ex) { redirect.addFlashAttribute("warning", ex.getMessage()); }
        return "redirect:/users";
    }

    @GetMapping("/users/{id}/password")
    String reset(@PathVariable long id, Model model) {
        model.addAttribute("form", new ResetForm(null));
        return resetView(id, model);
    }

    @PostMapping("/users/{id}/password")
    String reset(@PathVariable long id, @Valid @ModelAttribute("form") ResetForm form, BindingResult result,
                 @AuthenticationPrincipal AccountPrincipal actor, Model model, RedirectAttributes redirect) {
        if (!result.hasErrors()) {
            try {
                users.reset(id, form.newPassword(), actor.id());
                redirect.addFlashAttribute("notice", "密码已重置，旧会话将失效。");
                return "redirect:/users";
            } catch (BusinessException ex) { result.reject("business", ex.getMessage()); }
        }
        return resetView(id, model);
    }

    private String resetView(long id, Model model) {
        model.addAttribute("targetId", id);
        model.addAttribute("targetName", users.edit(id).userName());
        return "users/password";
    }

    private String formView(Long id, Model model) {
        model.addAttribute("id", id);
        model.addAttribute("roles", users.roles());
        return "users/form";
    }
}
