package cn.bdqn.sys.controller;

import cn.bdqn.security.AccountPrincipal;
import cn.bdqn.warehouse.OperationsDashboard;
import cn.bdqn.sys.dto.Forms.PasswordForm;
import cn.bdqn.sys.service.BusinessException;
import cn.bdqn.sys.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;

@Controller
@RequiredArgsConstructor
public class AccountController {
    private final UserService users;
    private final OperationsDashboard dashboard;

    @GetMapping("/login") String login() { return "auth/login"; }
    @GetMapping("/")
    String home(@AuthenticationPrincipal AccountPrincipal actor, Model model) {
        if (Navigation.managesOperations(actor)) model.addAttribute("dashboard", dashboard.summarize());
        return "home";
    }

    @GetMapping("/account/password")
    String password(Model model) {
        model.addAttribute("form", new PasswordForm(null, null, null));
        return "account/password";
    }

    @PostMapping("/account/password")
    String update(@Valid @ModelAttribute("form") PasswordForm form, BindingResult result,
                  @AuthenticationPrincipal AccountPrincipal actor, HttpServletRequest req, HttpServletResponse res) {
        if (!result.hasErrors()) {
            if (!form.newPassword().equals(form.confirmPassword())) {
                result.reject("password.mismatch", "两次输入的新密码不一致");
            } else {
                try {
                    users.changePassword(actor.id(), form.currentPassword(), form.newPassword());
                    new SecurityContextLogoutHandler().logout(req, res, SecurityContextHolder.getContext().getAuthentication());
                    return "redirect:/login?passwordChanged";
                } catch (BusinessException ex) { result.reject("business", ex.getMessage()); }
            }
        }
        return "account/password";
    }
}
