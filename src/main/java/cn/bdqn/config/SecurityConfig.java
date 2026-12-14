package cn.bdqn.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import java.nio.charset.StandardCharsets;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.session.SessionRegistryImpl;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.security.web.session.HttpSessionEventPublisher;

@Configuration
public class SecurityConfig {
    @Bean PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(12); }
    @Bean SessionRegistry sessionRegistry() { return new SessionRegistryImpl(); }
    @Bean @Profile("!account-reset")
    HttpSessionEventPublisher sessionEvents() { return new HttpSessionEventPublisher(); }

    @Bean @Profile("!account-reset")
    SecurityFilterChain web(HttpSecurity http, SessionRegistry sessions) throws Exception {
        var login = new LoginUrlAuthenticationEntryPoint("/login");
        http.authorizeHttpRequests(auth -> auth
                .requestMatchers("/login", "/css/**", "/js/**", "/webjars/**").permitAll()
                .dispatcherTypeMatchers(jakarta.servlet.DispatcherType.ERROR).permitAll()
                .requestMatchers("/users", "/users/**", "/queryuser", "/sys/userrole/FuzzySearchUser")
                    .hasAuthority("SMBMS_ADMIN")
                .requestMatchers("/bills", "/bills/**", "/providers", "/providers/**", "/warehouse", "/warehouse/**")
                    .hasAnyAuthority("SMBMS_ADMIN", "SMBMS_MANAGER")
                .anyRequest().authenticated())
            .addFilterBefore(new OncePerRequestFilter() {
                @Override
                protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res,
                        jakarta.servlet.FilterChain chain) throws jakarta.servlet.ServletException, java.io.IOException {
                    if ("POST".equals(req.getMethod()) && (req.getContextPath() + "/login").equals(req.getRequestURI())) {
                        String value = req.getParameter("password");
                        if (value != null && value.getBytes(StandardCharsets.UTF_8).length > 72) {
                            res.sendRedirect(req.getContextPath() + "/login?error");
                            return;
                        }
                    }
                    chain.doFilter(req, res);
                }
            }, UsernamePasswordAuthenticationFilter.class)
            .formLogin(form -> form.loginPage("/login").defaultSuccessUrl("/", true))
            .logout(logout -> logout.logoutSuccessUrl("/login?logout"))
            .exceptionHandling(errors -> errors.authenticationEntryPoint((req, res, ex) -> {
                if (!redirectHtmx(req, res)) login.commence(req, res, ex);
            }))
            .sessionManagement(session -> session
                .sessionFixation(fixation -> fixation.changeSessionId())
                .maximumSessions(-1).sessionRegistry(sessions)
                .expiredSessionStrategy(event -> {
                    if (!redirectHtmx(event.getRequest(), event.getResponse())) {
                        event.getResponse().sendRedirect(event.getRequest().getContextPath() + "/login?expired");
                    }
                }));
        return http.build();
    }

    private static boolean redirectHtmx(HttpServletRequest req, HttpServletResponse res) {
        if (!"true".equals(req.getHeader("HX-Request"))) return false;
        res.setHeader("HX-Redirect", req.getContextPath() + "/login");
        res.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        return true;
    }
}
