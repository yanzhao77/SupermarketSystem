package cn.bdqn.sys.service;

import cn.bdqn.security.AccountPrincipal;
import cn.bdqn.sys.dto.Forms.UserForm;
import cn.bdqn.sys.dto.UserListRow;
import cn.bdqn.sys.entity.SmbmsAddress;
import cn.bdqn.sys.entity.SmbmsRole;
import cn.bdqn.sys.entity.SmbmsUser;
import cn.bdqn.sys.mapper.SmbmsAddressMapper;
import cn.bdqn.sys.mapper.SmbmsRoleMapper;
import cn.bdqn.sys.mapper.SmbmsUserMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Objects;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
@lombok.RequiredArgsConstructor
public class UserService {
    private final SmbmsUserMapper users;
    private final SmbmsRoleMapper roles;
    private final SmbmsAddressMapper addresses;
    private final PasswordEncoder passwords;
    private final SessionRegistry sessions;

    public IPage<UserListRow> search(String name, Long role, long current, long size) {
        return users.findUsers(new Page<>(current, size), Lookup.strip(name), role);
    }

    public List<SmbmsRole> roles() {
        return roles.selectList(Wrappers.<SmbmsRole>lambdaQuery().orderByAsc(SmbmsRole::getId));
    }

    public UserForm edit(long id) {
        var row = Lookup.require(users.selectById(id));
        return new UserForm(row.getUserCode(), row.getUserName(), row.getGender(), row.getBirthday(),
                row.getPhone(), row.getAddress(), row.getUserRole());
    }

    @Transactional
    public void save(Long id, UserForm form, long actor) {
        var role = roles.selectById(form.userRole());
        if (role == null) throw new BusinessException("请选择有效角色");
        var row = id == null ? new SmbmsUser() : Lookup.require(users.selectById(id));
        boolean roleChanged = id != null && !Objects.equals(row.getUserRole(), form.userRole());
        if (roleChanged && id == actor) throw new BusinessException("不能修改自己的角色");
        boolean codeChanged = id != null && !Objects.equals(row.getUserCode(), form.userCode());
        if (codeChanged && id == actor) throw new BusinessException("不能修改自己的登录账号");
        try {
            var now = LocalDateTime.now(ZoneOffset.UTC);
            if (id == null) {
                row.setUserCode(form.userCode()).setUserName(form.userName().strip())
                    .setGender(form.gender()).setBirthday(form.birthday()).setPhone(form.phone())
                    .setAddress(form.address()).setUserRole(form.userRole()).setCreatedBy(actor).setCreationDate(now);
                users.insert(row);
            } else {
                users.update(Wrappers.<SmbmsUser>lambdaUpdate().eq(SmbmsUser::getId, id)
                    .set(SmbmsUser::getUserCode, form.userCode()).set(SmbmsUser::getUserName, form.userName().strip())
                    .set(SmbmsUser::getGender, form.gender()).set(SmbmsUser::getBirthday, form.birthday())
                    .set(SmbmsUser::getPhone, form.phone()).set(SmbmsUser::getAddress, form.address())
                    .set(SmbmsUser::getUserRole, form.userRole()).set(SmbmsUser::getModifyBy, actor)
                    .set(SmbmsUser::getModifyDate, now));
                if (roleChanged || codeChanged) expireAfterCommit(id);
            }
        } catch (DuplicateKeyException ex) {
            throw new BusinessException("登录账号已存在");
        }
    }

    @Transactional
    public void delete(long id, long actor) {
        if (id == actor) throw new BusinessException("不能删除当前账号");
        Lookup.require(users.selectById(id));
        addresses.delete(Wrappers.<SmbmsAddress>lambdaQuery().eq(SmbmsAddress::getUserId, id));
        users.deleteById(id);
        expireAfterCommit(id);
    }

    @Transactional
    public void reset(long id, String password, long actor) {
        if (id == actor) throw new BusinessException("请在账户设置中修改自己的密码");
        Lookup.require(users.selectById(id));
        writePassword(id, password, actor);
    }

    @Transactional
    public void resetOffline(String code, String password) {
        var row = users.selectOne(Wrappers.<SmbmsUser>lambdaQuery().eq(SmbmsUser::getUserCode, code));
        if (row == null) throw new BusinessException("找不到指定账号；请先初始化数据库");
        writePassword(row.getId(), password, row.getId());
    }

    @Transactional
    public void changePassword(long id, String current, String password) {
        var row = Lookup.require(users.lockById(id));
        if (row.getPasswordHash() == null || current.getBytes(StandardCharsets.UTF_8).length > 72
                || !passwords.matches(current, row.getPasswordHash())) {
            throw new BusinessException("当前密码不正确");
        }
        writePassword(id, password, id);
    }

    private void writePassword(long id, String password, long actor) {
        if (password == null || password.isBlank() || password.length() < 12
                || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new BusinessException("密码须至少 12 个字符，且 UTF-8 编码不超过 72 字节");
        }
        int changed = users.update(Wrappers.<SmbmsUser>lambdaUpdate().eq(SmbmsUser::getId, id)
                .set(SmbmsUser::getPasswordHash, passwords.encode(password))
                .set(SmbmsUser::getModifyBy, actor).set(SmbmsUser::getModifyDate, LocalDateTime.now(ZoneOffset.UTC)));
        if (changed != 1) throw new BusinessException("账号不存在或已被删除");
        expireAfterCommit(id);
    }

    private void expireAfterCommit(long id) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override public void afterCommit() {
                sessions.getAllPrincipals().stream().filter(p -> p instanceof AccountPrincipal a && a.id() == id)
                    .flatMap(p -> sessions.getAllSessions(p, false).stream()).forEach(SessionInformation::expireNow);
            }
        });
    }
}
