<div align="center">
  <h1>超市管理系统</h1>
  <p><strong>一个工作台，管理采购订单、供应商和员工账号</strong></p>
  <p><code>Java 25</code> · <code>Spring Boot 4.2</code> · <code>MySQL 9.7 LTS</code> · <code>单 JAR 部署</code></p>
  <p><a href="#界面预览">界面预览</a> · <a href="#快速启动">快速启动</a> · <a href="#功能与权限">功能与权限</a> · <a href="docs/REFACTORING.md">重构技术文档</a></p>
</div>

[![管理员工作台：用户管理、供应商管理、订单管理和账户设置](docs/screenshots/home.png)](docs/screenshots/home.png)

> 页面由 Thymeleaf 渲染，搜索和分页由 HTMX 局部刷新。页面、样式和脚本都随 JAR 打包，开发、构建和运行应用均不需要 Node.js、外部 Web 容器或单独的前端服务。MySQL 独立运行。

## 界面预览

以下截图来自实际运行的应用，使用独立的合成演示数据。点击图片可查看原图。

| 登录 | 用户管理 |
| :---: | :---: |
| [![登录页面](docs/screenshots/login.png)](docs/screenshots/login.png) | [![用户管理列表及角色筛选](docs/screenshots/users.png)](docs/screenshots/users.png) |
| **供应商管理** | **订单管理** |
| [![供应商管理列表](docs/screenshots/providers.png)](docs/screenshots/providers.png) | [![订单列表、供应商筛选和支付状态](docs/screenshots/bills.png)](docs/screenshots/bills.png) |

| 更多页面 | 截图 |
| --- | --- |
| 用户表单 | [新增用户](docs/screenshots/user-new.png) · [编辑用户](docs/screenshots/user-edit.png) · [重置用户密码](docs/screenshots/user-password.png) |
| 供应商表单 | [新增供应商](docs/screenshots/provider-new.png) · [编辑供应商](docs/screenshots/provider-edit.png) |
| 订单表单 | [新增订单](docs/screenshots/bill-new.png) · [编辑订单](docs/screenshots/bill-edit.png) |
| 账户设置 | [修改当前账号密码](docs/screenshots/account-password.png) |

## 快速启动

准备 **JDK 25** 和 **Docker Compose**，在 `pom.xml` 所在目录执行。Maven Wrapper 固定使用 Maven 3.9.11，首次构建需要从 Maven 仓库下载依赖。

### 1. 启动数据库

下面是**全新安装**的命令。有旧版数据卷时，先读[旧库迁移](#旧库迁移)，不要删除或覆盖原数据。

```sh
if [ ! -e .env ]; then
  (umask 077; printf 'SMBMS_DB_PASSWORD=%s\nSMBMS_ROOT_PASSWORD=%s\n' \
    "$(openssl rand -hex 24)" "$(openssl rand -hex 24)" > .env)
fi

docker compose up -d --wait
```

MySQL 默认监听 `127.0.0.1:3307`。`db/migrations/smbms_db.sql` 仅在空数据卷上自动导入；后续启动复用卷里的数据，不会重置账号或业务记录。

### 2. 构建并设置管理员密码

```sh
./mvnw clean verify          # Windows: mvnw.cmd clean verify
java -jar target/supermarket-system.jar --account-reset --smbms.reset-user=admin
```

新库包含 `admin` 账号，**没有默认网页登录密码**。重置命令在交互式终端提示输入并确认新密码，至少 12 个字符，UTF-8 编码不超过 72 字节。管理员已有可用密码时可以跳过重置；对正在使用的账号离线重置前，先停止应用，避免旧会话继续有效。

### 3. 启动并登录

```sh
java -jar target/supermarket-system.jar
```

打开 **<http://127.0.0.1:8080/>**，使用 `admin` 和刚设置的密码登录。也可以在 IDE 直接运行 `SupermarketSystemApplication.main()`；把工作目录设为包含 `.env` 的项目根目录。开发时可启用 `dev` 配置关闭模板缓存。

## 功能与权限

| 模块 | 能做什么 | 谁可以访问 |
| --- | --- | --- |
| **用户管理** · `/users` | 按姓名、角色筛选；分页、新增、编辑、删除、重置密码 | 管理员 |
| **供应商管理** · `/providers` | 查询、分页和增删改；有关联订单时禁止删除 | 管理员、经理 |
| **订单管理** · `/bills` | 按商品、供应商和支付状态筛选；分页及增删改 | 管理员、经理 |
| **账户设置** · `/account/password` | 验证当前密码后修改；成功后重新登录 | 所有已登录员工 |

所有写请求使用 POST 并校验 CSRF。应用默认仅绑定本机；对外部署前需配置 HTTPS、安全 Cookie、访问控制和登录限流。

## 数据库配置

| 配置项 | 本地默认值 |
| --- | --- |
| 镜像 | `mysql:9.7.4.1` |
| 主机与端口 | `127.0.0.1:3307` |
| 数据库 / 应用用户 | `smbms` / `smbms` |
| 应用连接密码 | `.env` 中的 `SMBMS_DB_PASSWORD` |
| 数据卷 | `supermarket-system_mysql-data-v2` |

**MySQL 连接密码与网页登录密码不同。** 应用读取工作目录的 `.env`（`KEY=value` 格式），只使用 `smbms` 用户连接，不使用 `SMBMS_ROOT_PASSWORD`。从其他目录启动时，可直接设置 `SMBMS_DB_PASSWORD`。连接外部数据库可设置 `SPRING_DATASOURCE_URL` 和 `SPRING_DATASOURCE_USERNAME`，生产环境建议配置带证书校验的 JDBC TLS。环境变量优先于 `.env`；若遇到 `Access denied for user 'smbms'`，请检查 IDE 或 shell 是否传入了旧的 `SMBMS_DB_PASSWORD` 或 `SPRING_DATASOURCE_PASSWORD`，再重启应用。

### 旧库迁移

只在**需要继续使用旧数据**时迁移。当前 Compose 默认挂载新卷；旧卷 `supermarket-system_mysql-data` 与新卷隔离，旧数据不会自动合并到新卷。先确认目标库和实际挂载，停止旧应用，备份并演练恢复。不要重导种子或执行 `docker compose down -v`。

1. 检查 `smbms_user.userCode`、`smbms_bill.billCode` 和 `smbms_provider.proCode` 无重复。
2. 确认 Compose 服务指向待迁移的旧库后，执行 [001-secure-accounts.sql](db/migrations/001-secure-accounts.sql)：

   ```sh
   docker compose exec -T mysql sh -c \
     'MYSQL_PWD="$MYSQL_PASSWORD" mysql -u "$MYSQL_USER" "$MYSQL_DATABASE"' \
     < db/migrations/001-secure-accounts.sql
   ```

3. 设置管理员密码并验证登录，再用同样的方式执行 [002-remove-legacy-passwords.sql](db/migrations/002-remove-legacy-passwords.sql)，移除旧明文密码列。其他账号须重新设置密码；新版不读取旧密码。

迁移脚本不适用于新库或已完成迁移的库。如果 DDL 执行到一半失败，先检查实际表结构，不要直接重试整个脚本。

## 技术栈与项目结构

| 组成 | 技术 |
| --- | --- |
| 应用与部署 | Java 25 · Spring Boot 4.2.0 · 内嵌 Jetty |
| 页面与交互 | Thymeleaf · HTMX · Bootstrap 5 · WebJars 本地资源 |
| 认证与数据 | Spring Security · BCrypt · MyBatis-Plus 3.5.16 · MySQL |
| 构建与验证 | Maven Wrapper · JUnit Jupiter · Spring MVC 测试 |

```text
src/main/java/cn/bdqn/          # 控制器、业务服务、权限与数据访问
src/main/resources/templates/  # Thymeleaf 页面和 HTMX 片段
src/main/resources/static/     # 应用样式和脚本
src/test/                      # MVC、权限和模板回归测试
compose.yaml                   # 本地 MySQL
db/migrations/smbms_db.sql                   # 新库初始化
db/migrations/                # 旧库增量迁移
docs/screenshots/             # 界面截图
```

更多架构决策、迁移依据和验收记录见 [重构技术文档](docs/REFACTORING.md)。
