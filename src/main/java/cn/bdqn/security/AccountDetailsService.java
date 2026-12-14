package cn.bdqn.security;

import cn.bdqn.sys.entity.SmbmsUser;
import cn.bdqn.sys.mapper.SmbmsRoleMapper;
import cn.bdqn.sys.mapper.SmbmsUserMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import java.util.Set;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
@lombok.RequiredArgsConstructor
public class AccountDetailsService implements UserDetailsService {
    private final SmbmsUserMapper users;
    private final SmbmsRoleMapper roles;
    private static final Set<String> ROLES = Set.of("SMBMS_ADMIN", "SMBMS_MANAGER", "SMBMS_EMPLOYEE");

    @Override
    public UserDetails loadUserByUsername(String username) {
        if (username == null || username.isBlank() || username.length() > 15) throw unknown();
        var account = users.selectOne(Wrappers.<SmbmsUser>lambdaQuery().eq(SmbmsUser::getUserCode, username));
        if (account == null || account.getUserRole() == null || account.getPasswordHash() == null) throw unknown();
        var role = roles.selectById(account.getUserRole());
        if (role == null || role.getRoleCode() == null || !ROLES.contains(role.getRoleCode())) throw unknown();
        return new AccountPrincipal(account.getId(), account.getUserCode(), account.getPasswordHash(), role.getRoleCode());
    }

    private UsernameNotFoundException unknown() { return new UsernameNotFoundException("账号不可用"); }
}
