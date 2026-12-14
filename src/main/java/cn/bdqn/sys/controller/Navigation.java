package cn.bdqn.sys.controller;

import cn.bdqn.security.AccountPrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice
public class Navigation {
    @ModelAttribute
    public void navigation(@AuthenticationPrincipal AccountPrincipal actor, Model model) {
        boolean admin = has(actor, "SMBMS_ADMIN");
        model.addAttribute("canManageUsers", admin);
        model.addAttribute("canManageOperations", managesOperations(actor));
        model.addAttribute("actorId", actor == null ? null : actor.id());
    }

    static boolean managesOperations(AccountPrincipal actor) {
        return has(actor, "SMBMS_ADMIN") || has(actor, "SMBMS_MANAGER");
    }

    private static boolean has(AccountPrincipal actor, String code) {
        return actor != null && actor.getAuthorities().contains(new SimpleGrantedAuthority(code));
    }
}
