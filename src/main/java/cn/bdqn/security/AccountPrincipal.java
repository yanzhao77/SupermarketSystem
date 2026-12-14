package cn.bdqn.security;

import java.util.List;
import org.springframework.security.core.CredentialsContainer;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

public final class AccountPrincipal implements UserDetails, CredentialsContainer {
    private final long id;
    private final String username;
    private final List<SimpleGrantedAuthority> authorities;
    private String password;
    private final boolean enabled;

    public AccountPrincipal(long id, String username, String password, String roleCode) {
        this.id = id;
        this.username = username;
        this.password = password;
        this.enabled = password != null;
        authorities = List.of(new SimpleGrantedAuthority(roleCode));
    }

    public long id() { return id; }
    @Override public String getUsername() { return username; }
    @Override public String getPassword() { return password; }
    @Override public List<SimpleGrantedAuthority> getAuthorities() { return authorities; }
    @Override public boolean isEnabled() { return enabled; }
    @Override public void eraseCredentials() { password = null; }
    @Override public int hashCode() { return Long.hashCode(id); }
    @Override public boolean equals(Object other) {
        return other instanceof AccountPrincipal account && account.id == id;
    }
}
