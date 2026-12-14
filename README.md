<div align="center">
  <h1>超市管理系统</h1>
  <p><strong>从采购下单到仓库收发，在同一个工作台管理。</strong></p>
  <p><code>Java 25</code> · <code>Spring Boot 4.2</code> · <code>MySQL 9.7 LTS</code> · <code>单 JAR 部署</code></p>
  <p><a href="#界面预览">界面预览</a> · <a href="#快速启动">快速启动</a> · <a href="#已有数据库如何升级">数据库升级</a> · <a href="#功能与权限">功能与权限</a></p>
</div>

[![首页工作台及经营与库存看板](docs/screenshots/home.png)](docs/screenshots/home.png)

**首页看经营，仓库查结余。** 首页汇总订单总数、未支付单数、累计订单金额、供应商数量和低库存预警，附最近 7 日采购订单趋势。仓库模块独立记录商品每次出入库，不把采购订单当成已收货库存。

## 界面预览

以下 19 张截图来自实际运行的应用，使用独立的合成演示数据。点击图片可查看原图。

| 库存明细 | 出入库流水 |
| :---: | :---: |
| [![按仓库查看商品库存与预警状态](docs/screenshots/warehouse.png)](docs/screenshots/warehouse.png) | [![出入库流水、库存结余和操作人](docs/screenshots/warehouse-movements.png)](docs/screenshots/warehouse-movements.png) |
| **采购订单** | **仓库与商品档案** |
| [![采购订单列表与支付状态](docs/screenshots/bills.png)](docs/screenshots/bills.png) | [![仓库与商品档案维护](docs/screenshots/warehouse-catalog.png)](docs/screenshots/warehouse-catalog.png) |

| 更多页面 | 截图 |
| --- | --- |
| 仓库 | [仅低库存](docs/screenshots/warehouse-low-stock.png) · [登记入库](docs/screenshots/warehouse-inbound.png) · [登记出库](docs/screenshots/warehouse-outbound.png) |
| 订单 | [新增订单](docs/screenshots/bill-new.png) · [编辑订单](docs/screenshots/bill-edit.png) |
| 供应商 | [供应商列表](docs/screenshots/providers.png) · [新增供应商](docs/screenshots/provider-new.png) · [编辑供应商](docs/screenshots/provider-edit.png) |
| 员工账号 | [用户列表](docs/screenshots/users.png) · [新增用户](docs/screenshots/user-new.png) · [编辑用户](docs/screenshots/user-edit.png) · [重置用户密码](docs/screenshots/user-password.png) |
| 访问与账户 | [登录](docs/screenshots/login.png) · [修改当前账号密码](docs/screenshots/account-password.png) |

## 快速启动

准备 **JDK 25** 和 **Docker Compose**，在 `pom.xml` 所在目录执行。以下步骤适合**全新安装**；复用已有数据库时，先查看[升级说明](#已有数据库如何升级)。

### 1. 启动 MySQL

```sh
if [ ! -e .env ]; then
  (umask 077; printf 'SMBMS_DB_PASSWORD=%s\nSMBMS_ROOT_PASSWORD=%s\n' \
    "$(openssl rand -hex 24)" "$(openssl rand -hex 24)" > .env)
fi

docker compose up -d --wait
```

MySQL 监听 `127.0.0.1:3307`，使用 `smbms` 数据库和应用用户。空数据卷会自动执行[基础初始化 SQL](db/migrations/smbms_db.sql)和[仓库建表 SQL](db/migrations/003-warehouse.sql)；已有数据卷不会重新导入。

### 2. 构建应用，设置管理员密码

```sh
./mvnw clean verify          # Windows: mvnw.cmd clean verify
java -jar target/supermarket-system.jar --account-reset --smbms.reset-user=admin
```

新库包含 `admin` 账号，但**没有默认网页登录密码**。重置命令会提示输入和确认新密码：至少 12 个字符，UTF-8 编码不超过 72 字节。管理员已有可用密码时可跳过这一步；若要离线重置正在使用的账号，请先停止应用。

### 3. 启动并登录

```sh
java -jar target/supermarket-system.jar
```

打开 **<http://127.0.0.1:8080/>**，用 `admin` 和你设置的密码登录。也可从 IDE 运行 `SupermarketSystemApplication.main()`，将工作目录设为包含 `.env` 的项目根目录；`dev` 配置可关闭模板缓存。

## 功能与权限

| 模块 | 使用场景 | 访问角色 |
| --- | --- | --- |
| **经营与库存看板** · `/` | 查看采购概况、7 日订单趋势、仓库统计和低库存明细 | 管理员、经理 |
| **仓库管理** · `/warehouse` | 维护仓库与商品档案，登记收发、查库存和出入库流水 | 管理员、经理 |
| **采购订单** · `/bills` | 按商品、供应商和支付状态查询，新增、编辑或删除订单 | 管理员、经理 |
| **供应商** · `/providers` | 维护供应商；有关联订单时禁止删除 | 管理员、经理 |
| **用户管理** · `/users` | 筛选用户、维护角色和重置员工密码 | 管理员 |
| **账户设置** · `/account/password` | 验证当前密码后改密，成功后重新登录 | 所有已登录用户 |

### 仓库怎么用

1. 打开 **仓库管理 → 仓库与商品档案**。先建仓库，再录入商品 SKU、计量单位和预警阈值。
2. 通过 **登记入库** 录入期初库存。后续收发货时分别登记入库或出库，可在备注填写采购单号。
3. 用 **库存明细** 按仓库、SKU 或商品名称查询，用 **仅低库存** 找出当前库存小于或等于阈值的记录。流水可核对操作人、时间和登记后的库存结余。

库存以「仓库 × 商品」分别记账。库存不足时拒绝出库，重复提交同一张单据不会重复记账。流水不直接修改；需要更正时登记反向流水并写明原因。**新增或支付订单不会自动增加库存。**

### 看板数字怎么算

- **采购订单、订单总额、供应商**：来自当前数据库的累计数据。订单总额含未支付采购单，不代表实付金额或销售额。
- **近 7 日采购订单量**：按订单创建时间（UTC）统计，可展开每日数据表。历史订单仍计入累计指标；最近没有新订单时，趋势为零。
- **低库存**：统计已登记且达到预警条件的「仓库 × 商品」组合，不把不同单位的商品数量相加。打开或刷新首页时重新从 MySQL 汇总。

## 已有数据库如何升级

**已经使用新版账号结构，只缺仓库功能**：备份并确认当前 Compose 指向要升级的库，然后执行其中这一条增量迁移：

```sh
docker compose exec -T mysql sh -c \
  'MYSQL_PWD="$MYSQL_PASSWORD" mysql -u "$MYSQL_USER" "$MYSQL_DATABASE"' \
  < db/migrations/003-warehouse.sql
```

脚本只创建仓库、商品、库存和出入库流水四张表，可以重复执行；不修改已有订单、用户或供应商，也不会导入示例库存。然后构建并启动新版应用。**不要重导初始化 SQL，也不需要删除数据卷或重建容器。**

<details>
<summary>如果仍在使用含明文密码列的旧数据库</summary>

先停止旧应用、确认实际挂载并备份。当前 Compose 默认使用 `supermarket-system_mysql-data-v2`，旧卷 `supermarket-system_mysql-data` 中的数据不会自动合并到新卷。

1. 检查用户编码 `userCode`、订单编码 `billCode` 和供应商编码 `proCode` 无重复。
2. 确认连接目标是旧库后，用与上文相同的导入方式执行 [001-secure-accounts.sql](db/migrations/001-secure-accounts.sql)。
3. 设置管理员密码并验证登录，再执行 [002-remove-legacy-passwords.sql](db/migrations/002-remove-legacy-passwords.sql) 移除旧明文密码列；其他账号需要重新设置密码。
4. 最后执行 [003-warehouse.sql](db/migrations/003-warehouse.sql)。

`001`、`002` 不适用于新库或已完成对应迁移的库。若 DDL 执行到一半失败，先核对表结构，不要直接重试整个脚本。不要用 `docker compose down -v` 做升级。

</details>

## 配置与技术栈

| 配置项 | 默认值或用法 |
| --- | --- |
| 应用地址 | `http://127.0.0.1:8080/` |
| 数据库 | `mysql:9.7.4.1` · `127.0.0.1:3307` · `smbms` |
| 应用连接密码 | 工作目录 `.env` 中的 `SMBMS_DB_PASSWORD`；不是网页登录密码 |
| 数据卷 | `supermarket-system_mysql-data-v2` |
| 外部数据库 | `SPRING_DATASOURCE_URL`、`SPRING_DATASOURCE_USERNAME`、`SMBMS_DB_PASSWORD` |

`.env` 采用 `KEY=value` 格式，不应提交。环境变量会覆盖文件中的值；若 MySQL 报 `Access denied for user 'smbms'`，检查 IDE 或终端是否还传入旧的 `SMBMS_DB_PASSWORD` 或 `SPRING_DATASOURCE_PASSWORD`，以及应用工作目录是否正确。应用只使用业务账号，不使用 `SMBMS_ROOT_PASSWORD`。对外部署前应配置 HTTPS、安全 Cookie、访问控制、登录限流和带证书校验的数据库 TLS。

- **后端**：Java 25、Spring Boot 4.2.0、内嵌 Jetty、Spring Security、MyBatis-Plus 和 Spring JDBC。
- **页面**：Thymeleaf 服务端渲染整页和片段，HTMX 仅替换列表区域，Bootstrap 样式通过 WebJars 随包提供。
- **构建**：Maven Wrapper 3.9.11，首次下载依赖需访问 Maven 仓库。整个应用打成一个可执行 JAR，开发、构建和运行都不需要 Node.js、CDN 或独立前端服务。

```text
src/main/java/cn/bdqn/          控制器、权限、订单和仓库服务
src/main/resources/templates/  Thymeleaf 页面与 HTMX 片段
src/main/resources/static/     页面样式和脚本
src/test/                      MVC、权限和模板回归测试
db/migrations/                 新库初始化与已有数据库的增量脚本
compose.yaml                   本地 MySQL 服务
docs/screenshots/              应用界面截图
```

更多架构与迁移背景见 [重构技术文档](docs/REFACTORING.md)。
