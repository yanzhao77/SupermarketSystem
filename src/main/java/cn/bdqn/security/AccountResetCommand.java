package cn.bdqn.security;

import cn.bdqn.sys.service.UserService;
import java.util.Arrays;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("account-reset")
public class AccountResetCommand implements ApplicationRunner {
    private final UserService users;
    private final String userCode;

    public AccountResetCommand(UserService users, @Value("${smbms.reset-user:}") String userCode) {
        this.users = users;
        this.userCode = userCode;
    }
    @Override
    public void run(ApplicationArguments args) {
        // Do not permit passwords in arguments, environment variables, or application logs.
        var console = System.console();
        if (console == null || !console.isTerminal() || userCode.isBlank()) {
            throw new IllegalStateException("请从交互式终端配置 --smbms.reset-user，再运行密码重置命令");
        }
        char[] password = console.readPassword("新密码（至少 12 个字符，最多 72 字节）：");
        if (password == null) throw new IllegalStateException("已取消");
        char[] confirmation = null;
        try {
            confirmation = console.readPassword("再次输入：");
            if (!Arrays.equals(password, confirmation)) throw new IllegalArgumentException("两次密码不一致");
            users.resetOffline(userCode, new String(password));
            console.printf("账号密码已重置。%n");
        } finally {
            Arrays.fill(password, '\0');
            if (confirmation != null) Arrays.fill(confirmation, '\0');
        }
    }
}
