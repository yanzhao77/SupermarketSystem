package cn.bdqn;

import cn.bdqn.security.AccountPrincipal;
import cn.bdqn.sys.dto.UserListRow;
import cn.bdqn.sys.service.BusinessException;
import cn.bdqn.sys.service.UserService;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "spring.datasource.password=test-not-used")
@AutoConfigureMockMvc
class SupermarketSystemApplicationTests {
    @Autowired MockMvc mvc;
    @MockitoBean UserService users;

    private static AccountPrincipal admin() { return new AccountPrincipal(1, "admin", "unused", "SMBMS_ADMIN"); }
    private static AccountPrincipal manager() { return new AccountPrincipal(2, "manager", "unused", "SMBMS_MANAGER"); }

    @Test void loginAndLocalAssetsArePublic() throws Exception {
        mvc.perform(get("/login")).andExpect(status().isOk()).andExpect(content().string(containsString("name=\"_csrf\"")));
        mvc.perform(get("/webjars/htmx.org/2.0.8/dist/htmx.min.js")).andExpect(status().isOk());
        mvc.perform(get("/webjars/bootstrap/5.3.8/css/bootstrap.min.css")).andExpect(status().isOk());
        mvc.perform(get("/webjars/bootstrap-icons/1.13.1/font/fonts/bootstrap-icons.woff2")).andExpect(status().isOk());
    }

    @Test void protectedPagesRequireAuthenticationForFullAndPartialRequests() throws Exception {
        mvc.perform(get("/users")).andExpect(status().isFound()).andExpect(redirectedUrl("/login"));
        mvc.perform(get("/users").header("HX-Request", "true"))
            .andExpect(status().isUnauthorized()).andExpect(header().string("HX-Redirect", "/login"));
        mvc.perform(get("/users").with(user(manager()))).andExpect(status().isForbidden());
        mvc.perform(get("/bills").with(user(new AccountPrincipal(3, "employee", "unused", "SMBMS_EMPLOYEE"))))
            .andExpect(status().isForbidden());
    }

    @Test void listingAndHistoryRestoreRenderFullPageButHtmxRendersOnlyResults() throws Exception {
        Page<UserListRow> page = new Page<>(1, 10, 12);
        page.setRecords(List.of(new UserListRow(2L, "demo", "示例用户", 1, null, 2L, "经理")));
        when(users.search("", 0L, 1, 10)).thenReturn(page);
        mvc.perform(get("/users").with(user(admin())))
            .andExpect(status().isOk()).andExpect(content().string(containsString("<html")))
            .andExpect(content().string(containsString("查询")));
        mvc.perform(get("/users").with(user(admin())).header("HX-Request", "true"))
            .andExpect(status().isOk()).andExpect(header().string("Cache-Control", "no-store"))
            .andExpect(header().string("Vary", containsString("HX-History-Restore-Request")))
            .andExpect(content().string(not(containsString("<html"))))
            .andExpect(content().string(containsString("示例用户")))
            .andExpect(content().string(containsString("共 12 条")));
        mvc.perform(get("/users").with(user(admin())).header("HX-Request", "true").header("HX-History-Restore-Request", "true"))
            .andExpect(content().string(containsString("<html")));
    }

    @Test void invalidPagingIsRejectedBeforeQuerying() throws Exception {
        mvc.perform(get("/users?current=0").with(user(admin()))).andExpect(status().isBadRequest());
        mvc.perform(get("/users?size=101").with(user(admin()))).andExpect(status().isBadRequest());
        verifyNoInteractions(users);
    }

    @Test void oldUserLinksRetainFilters() throws Exception {
        mvc.perform(get("/sys/userrole/FuzzySearchUser?roleId=2&pageIndex=3").with(user(admin())))
            .andExpect(redirectedUrl("/users?userRole=2&current=3"));
    }

    @Test void stateChangesRequireCsrfAndAppropriateAuthority() throws Exception {
        mvc.perform(post("/users/2/delete").with(user(admin()))).andExpect(status().isForbidden());
        mvc.perform(post("/users/2/delete").with(user(manager())).with(csrf())).andExpect(status().isForbidden());
        verifyNoInteractions(users);
        mvc.perform(post("/users/2/delete").with(user(admin())).with(csrf())).andExpect(redirectedUrl("/users"));
        verify(users).delete(2L, 1L);
    }

    @Test void passwordErrorsDoNotEchoTheEnteredValues() throws Exception {
        doThrow(new BusinessException("当前密码不正确")).when(users).changePassword(1, "sensitive-current", "temporary-new-password");
        mvc.perform(post("/account/password").with(user(admin())).with(csrf())
                .param("currentPassword", "sensitive-current").param("newPassword", "temporary-new-password")
                .param("confirmPassword", "temporary-new-password"))
            .andExpect(status().isOk()).andExpect(content().string(containsString("当前密码不正确")))
            .andExpect(content().string(not(containsString("sensitive-current"))))
            .andExpect(content().string(not(containsString("temporary-new-password"))));
    }
}
