# 超市管理系统重构方案：无 Node.js 的单 JAR 应用

2026-12-14 · 重构已实施并在隔离库验收 · 迁移前基线 `pom.xml` SHA-256 前 12 位：`faa8d0270f92`

## 1. 架构决策

采用 **Spring Boot 4.2.0 + 内嵌 Jetty + Thymeleaf + HTMX + Bootstrap 5**。Spring MVC 在服务端渲染 HTML，浏览器通过 HTMX 局部更新列表和表单。页面、样式、脚本和后端代码一起打入 `target/supermarket-system.jar`。

| 环节 | 必需条件 | 验收标准 |
|---|---|---|
| 开发 | JDK 25、Maven、可用的 MySQL | 在 IDE 运行 `SupermarketSystemApplication.main()` 即可打开页面，不启动前端开发服务器 |
| 构建 | JDK 25、Maven；集成测试使用隔离数据库 | 在没有 Node.js、npm、npx 的环境执行 `mvn clean verify`，构建插件也不得下载或调用 Node.js |
| 运行 | Java 25、数据库连接配置、可用的 MySQL | 仅部署一个应用 JAR，单个 JVM 在 `8080` 同时提供页面和静态资源；无需安装 Web 容器、Nginx 或前端服务 |

**单 JAR 不包含 MySQL。** 保留现有 Docker Compose 数据库，也可通过环境变量连接外部 MySQL。Jetty 是 JAR 内的 HTTP 服务器，不是额外进程。浏览器仍会执行随包提供的 JavaScript，不需要 Node.js。

本方案已替代此前的 JSP/WAR 和 Vue/Vite 方案。原有数据库仍保持原状；使用现有库前请按 [README](../README.md) 完成备份、增量迁移和管理员初始化。

## 2. 当前基线与迁移依据

前次检查使用 JDK 25.0.3、系统 Maven 3.10.2。下列结果来自原始代码和临时副本，**不是新架构的测试结果**。Java 文件路径相对 `src/main/java/cn/bdqn/`。

| 位置 | 已复现的问题 | 迁移处理 |
|---|---|---|
| `utils/CodeGenerator.java:6-11` | 缺少旧生成器 API，27 条编译错误 | 将生成器移出应用源码集，保留到独立工具目录；不要为了生成器把模板依赖带回运行时 |
| `sys/controller/LoginController.java:5-6`、`UserroleController.java:6` | `javax.servlet.http` 相关错误 7 条 | 登录交给 Spring Security；页面使用 `Model` 和参数对象，仍需 Servlet 类型时使用 `jakarta.servlet` |
| `sys/controller/UserroleController.java:41-42`、`sys/service/impl/UserroleServiceImpl.java:35-39` | Lombok getter 不可见，7 条错误 | 在 `maven-compiler-plugin` 显式配置 Lombok 注解处理器 |
| `config/MybatisPlusConfig.java:8-21` | 旧分页插件失效，3 条错误 | 使用新分页插件并清理错误的 Mapper 扫描路径 |
| `src/test/java/cn/bdqn/SupermarketSystemApplicationTests.java` | 上述 44 条主编译错误修复后，测试仍报 4 条 JUnit 4 错误 | 改用 `org.junit.jupiter.api.Test`，删除 `@RunWith` 和旧 Runner，保留 `@SpringBootTest` |

临时副本修复后曾通过 `clean verify`，但唯一的 `contextLoads()` 未覆盖实际请求。启动旧 WAR 后，`/queryuser` 返回 200 却没有用户行；搜索时缺失 `userrole` 视图或角色参数为空会返回 500。改为用户与角色联表后，12 条样本按每页 10 条得到 10、2 行，角色 2 得到 3 行。这组结果作为新页面的回归基准。

首次下载 `json-path:3.0.0` 时 Maven 镜像曾发生 TLS 握手失败，重试后成功。依赖下载失败与 Java 编译失败应分开排查，不关闭 TLS 校验。

## 3. 构建与项目结构

### 3.1 Maven 改造清单

| 范围 | 目标变更 |
|---|---|
| 打包 | `packaging` 改为 `jar`，`build.finalName` 指定 `supermarket-system`；保留 `spring-boot-maven-plugin` 的可执行包重打包能力 |
| Web | 用 `spring-boot-starter-webmvc` 替换原 Web starter，排除 `spring-boot-starter-tomcat`；引入 `spring-boot-starter-jetty`，不要设为 `provided` |
| 页面与安全 | 引入 `spring-boot-starter-thymeleaf`、`spring-boot-starter-security`、`spring-boot-starter-validation`；测试加入 `spring-security-test` |
| 移除 | 删除独立 Tomcat、Jasper、JSTL API 和实现、FreeMarker starter 及对应闲置版本属性；不引入 Maven 前端构建插件 |
| 持久化 | 保留 `mybatis-plus-spring-boot4-starter:3.5.16`、Connector/J `26.10.0`；增加同版本 `mybatis-plus-jsqlparser` |
| 编译与测试 | 沿用 Boot 父 POM 管理的 Lombok 与编译插件版本；升级目前固定在 Maven 3.5.4 的 Wrapper，校验发行包并恢复 `mvnw` 执行权限。升级前使用系统 `mvn` |

关键配置片段，分别合入现有 `dependencies` 和 `build`，不是完整 POM：

```xml
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-webmvc</artifactId>
    <exclusions>
        <exclusion>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-tomcat</artifactId>
        </exclusion>
    </exclusions>
</dependency>
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-jetty</artifactId>
</dependency>
```

```xml
<build>
    <finalName>supermarket-system</finalName>
    <plugins>
        <plugin>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-maven-plugin</artifactId>
        </plugin>
        <plugin>
            <groupId>org.apache.maven.plugins</groupId>
            <artifactId>maven-compiler-plugin</artifactId>
            <configuration>
                <annotationProcessorPaths>
                    <path>
                        <groupId>org.projectlombok</groupId>
                        <artifactId>lombok</artifactId>
                        <version>${lombok.version}</version>
                    </path>
                </annotationProcessorPaths>
            </configuration>
        </plugin>
    </plugins>
</build>
```

以 `mvn dependency:tree` 和最终 JAR 内容确认容器替换成功，不能只检查 POM 的直接依赖。移除 `ServletInitializer.java`，保留 `SupermarketSystemApplication` 作为唯一应用入口。

### 3.2 目标目录

```text
src/main/
├── java/cn/bdqn/
│   ├── SupermarketSystemApplication.java
│   ├── config/                  # Jetty、Security、MyBatis-Plus 配置
│   └── sys/
│       ├── controller/          # 请求绑定、校验、选择整页或片段
│       ├── service/             # 业务规则、事务和权限边界
│       ├── mapper/              # 数据库访问
│       ├── entity/              # 表实体，不直接作为页面模型
│       └── dto/                 # 查询参数、编辑表单、只读列表行
└── resources/
    ├── application.properties
    ├── mapper/sys/
    ├── templates/
    │   ├── fragments/           # 导航、提示、分页
    │   ├── auth/login.html
    │   ├── dashboard/index.html
    │   ├── users/               # index.html、results.html、form.html
    │   ├── bills/
    │   └── providers/
    └── static/
        ├── css/app.css
        └── js/app.js
```

实现采用 Maven WebJars：Bootstrap 5.3.8、Bootstrap Icons 1.13.1、HTMX 2.0.8。资源与许可证随原始 WebJar 打包，由 Spring MVC 在 `/webjars/**` 同源提供。Thymeleaf 用 `@{...}` 生成地址。不依赖 CDN、不编译 Sass、不执行 npm。Jetty 和验证 starter 带入的 `tomcat-embed-el` 也已排除，改用 Expressly。

移除 `application.properties` 中的 `spring.mvc.view.prefix` 和 `spring.mvc.view.suffix`，使用 Thymeleaf 默认模板目录；仅在开发配置中关闭模板缓存。迁移时先核对 `frontend/` 是否有后续人工改动，再清理 Vue/Vite 脚手架和专用忽略项。替代页面与权限规则验收后移除 `src/main/webapp/`，包括 `web.xml`、手工 JAR、JSP、旧 jQuery 脚本及 `.do` 链接。

## 4. 页面与交互契约

### 4.1 路由与旧功能映射

| 模块 | 目标请求 | 行为 |
|---|---|---|
| 登录与退出 | `GET /login`、`POST /login`、`POST /logout` | Thymeleaf 登录表单，Security 认证及注销；退出后旧会话不可用 |
| 首页 | `GET /` | 认证后展示可访问模块，不显示未实现功能 |
| 用户管理 | `GET /users` | 首次打开即加载用户和角色选项；搜索、翻页复用同一查询 |
| 供应商 | `GET /providers` | 根据名称查询、分页，替换 `/jsp/provider.do` |
| 订单 | `GET /bills` | 按商品、供应商、支付状态查询，统一旧的 `queryBill` 与空实现 `queryOrders` |
| 账户 | `GET /account/password`、`POST /account/password` | 校验当前密码后更新，成功后要求重新登录 |

认证、首页、用户查询、供应商、订单、改密及业务写操作均已迁移。权限按 README 中的角色矩阵生效。迁移期 `/queryuser` 和 `/sys/userrole/FuzzySearchUser` 只做受保护的 GET 兼容重定向，映射旧参数并保留筛选条件；不要转发到 JSP。旧写请求不得通过 GET 重放。

### 4.2 同一地址支持整页与局部刷新

`GET /users` 使用同一个 Controller 和 Service。普通请求返回 `users/index`，其中嵌入 `users/results :: results`；`HX-Request: true` 仅返回结果片段。片段根元素始终是 `id="results"`，表格、空状态、总数与分页一起替换。历史恢复请求应返回整页。响应声明 `Vary: HX-Request, HX-History-Restore-Request`；用户数据设置 `Cache-Control: no-store`，敏感页面禁用 HTMX 历史快照。

```html
<form method="get" th:action="@{/users}" th:attr="hx-get=@{/users}"
      hx-target="#results" hx-swap="outerHTML" hx-push-url="true">
  <label for="user-name">用户名</label>
  <input id="user-name" type="search" name="userName" th:value="${userName}">
  <label for="user-role">角色</label>
  <select id="user-role" name="userRole">
    <option value="">全部角色</option>
    <option th:each="role : ${roles}" th:value="${role.id}"
            th:text="${role.roleName}" th:selected="${role.id == userRole}"></option>
  </select>
  <button type="submit">查询</button>
</form>
<div th:replace="~{users/results :: results}"></div>
```

搜索时页码重置为 1；翻页链接同时提供普通 `href` 与 HTMX 请求，携带姓名、角色、页码及每页条数。刷新、返回、复制地址和禁用 JavaScript 时均应恢复相同条件。加载中显示进度，失败保留原表格并提供重试；结果数量通过 `aria-live="polite"` 提示。会话过期时 HTMX 请求用非 3xx 响应携带 `HX-Redirect: /login` 做整页跳转，避免将登录表单替换进表格。

## 5. 用户查询与数据约束

`UserroleMapper.xml` 目前没有查询语句，`BaseMapper<Userrole>.selectPage` 会访问不存在的 `userrole`。改用只读投影 `UserListRow`，不创建视图，不把密码字段加载到列表。将旧 `UserroleServiceImpl` 的恒真姓名判断、可空角色拆箱、`page.setTotal(3L)` 一并移除。

- 参数统一为 `userName`、`userRole`、`current`、`size`。姓名去首尾空白，空白忽略；角色缺省或 0 表示全部。兼容入口将 `roleId`、`pageIndex` 映射到新参数，冲突时新参数优先。
- `current` 默认 1 且必须为正，`size` 默认 10，允许 1–100；非法参数返回 400。使用带泛型的 `Page<UserListRow>`，不让请求直接绑定数据库实体或插件分页对象。
- 仅保留启动类的 `@MapperScan("cn.bdqn.sys.mapper")`。使用 `MybatisPlusInterceptor`，将 `PaginationInnerInterceptor(DbType.MYSQL)` 放在拦截器链末尾，由插件负责计数和物理分页。

以下为 `mapper/sys` 中的目标查询示例，Mapper 使用 `@Param("name")` 和 `@Param("role")` 绑定参数，分页对象作为首参：

```xml
<select id="findUsers" resultType="cn.bdqn.sys.dto.UserListRow">
    SELECT u.id, u.userCode, u.userName, u.gender, u.phone, u.userRole, r.roleName
    FROM smbms_user u LEFT JOIN smbms_role r ON r.id = u.userRole
    <where>
        <if test="name != null and name != ''">
            AND u.userName LIKE CONCAT('%', #{name}, '%')
        </if>
        <if test="role != null and role != 0">AND u.userRole = #{role}</if>
    </where>
    ORDER BY u.id
</select>
```

角色选项由服务层加载，不再由 Controller 调用另一个 Controller。页面用 `th:text` 输出数据；旧列表的性别映射与 SQL 注释相反，需核准业务枚举后统一。没有年龄数据时不展示空表头。

## 6. 认证、权限与数据库迁移

旧副本在未登录时也能访问用户查询，`SmbmsUserServiceImpl.login()` 按明文口令查询，旧 Session 保存完整实体。以下要求在暴露业务页面前完成：

1. **认证与授权**：使用 Spring Security 表单登录，公开登录页及必要静态资源，其他路由默认受保护。第一期用户管理仅向管理员开放，其他角色默认拒绝，后续逐模块明确授权。普通请求和 HTMX 请求执行相同检查，隐藏按钮不能代替后端授权。
2. **会话和写操作**：认证成功后轮换会话 ID，只保存必要身份信息。使用 POST 修改数据，保留 CSRF；普通表单使用 Thymeleaf 与 Security 集成生成的令牌，HTMX 写请求随表单提交令牌或在同源请求头附加令牌。未授权返回 403。关闭生产 Mapper DEBUG，日志不输出口令和完整个人资料。
3. **密码迁移**：`db/migrations/smbms_db.sql:117` 的 `userPassword varchar(15)` 无法容纳安全哈希。先备份，在隔离库演练新增 `password_hash varchar(255)`，用 `PasswordEncoder` 完成一次性受控转换或强制重置。核验所有启用账号均已迁移后切换认证，不保留明文登录回退。清除旧值，后续再删除旧列。更新新库初始化流程，取消固定公开密码。
4. **数据保护**：保留 `smbms` 和 `${SMBMS_DB_PASSWORD}` 环境变量，应用不使用 root。当前本机端口 `127.0.0.1:3307`。项目目录移动后，旧容器曾绑定旧路径的 SQL；维护前确认实际挂载及数据卷 `supermarket-system_mysql-data`。禁止用 `docker compose down -v` 或重放含 `DROP TABLE` 的初始化脚本执行升级。

## 7. 实施顺序与完成条件

| 阶段 | 工作内容 | 通过条件 |
|---|---|---|
| A · 恢复构建 | 单独整理目录移动；处理 44 条主源码错误、JUnit、Wrapper；改为 Jetty JAR，引入 Thymeleaf 和本地资源 | 干净构建成功，JAR 能启动并渲染登录页，不包含 Tomcat、Jasper 或 JSP；未迁移页面不对外开放 |
| B · 建立登录边界 | 引入 Security、完成密码迁移演练、登录、首页、注销 | 匿名和越权访问被阻止，失效会话无法复用，缺少 CSRF 的写请求被拒绝 |
| C · 用户查询 | 联表查询、用户整页与片段、筛选、分页和旧入口兼容 | 固定样本通过下方矩阵；在启用和禁用 JavaScript 的浏览器中都可查找和翻页 |
| D · 模块迁移 | 逐个迁移订单、供应商、改密和授权范围内的增删改；清理旧资源与脚手架，更新 README | 每个入口有对应处理器和测试；不存在旧 `.do`、JSP 直链或占位按钮 |
| E · 发布 | CI 从干净检出打包，在只有 Java 与数据库连接的环境验证产物 | 不运行前端构建或前端进程；不访问 CDN；单端口完成登录、查询与退出 |

**回退策略**：每阶段独立提交并记录可用产物。应用回退只使用与当前数据库结构和认证方式兼容的已验收版本。密码迁移单独安排维护窗口，切换前验证备份可恢复；切换后优先暂停访问并向前修复，不恢复明文认证或重新开放缺少鉴权的旧系统。

### 7.1 自动化与浏览器验收

| 场景 | 期望结果 |
|---|---|
| 使用隔离 MySQL 的 12 用户样本，管理员首次访问 `/users` | 10 行、总数 12、共 2 页；第 2 页 2 行，ID 不重复 |
| 省略角色、传空值或角色 0；筛选角色 2 | 前三者结果一致；角色 2 返回 3 行；过滤条件翻页后不丢失 |
| 空白姓名、无匹配结果、`current=0`、`size=101` | 空白不筛选；无结果显示空状态；非法分页返回 400 |
| 同一 URL 普通请求、HTMX 请求与历史恢复 | 整页、单个结果片段、整页；刷新不出现孤立表格，过期会话不把登录页嵌入列表 |
| 未登录、非管理员、无 CSRF 令牌、已退出 | 分别验证登录跳转、403、403、旧会话失效；HTML 和日志不含密码 |
| 禁止浏览器访问外部网络 | 页面样式、图标、查询和翻页可用；本地资源无 404；无 Node.js 服务 |

按层编写测试：Jupiter 单元测试验证参数规范化；真实 MySQL 测试验证 SQL、总数与排序；Spring MVC 与 Security 测试覆盖页面、片段和授权；启动最终 JAR 做浏览器验收。不要把 `contextLoads()` 通过等同于功能通过。

### 7.2 迁移完成后的构建与启动

在 `pom.xml` 所在目录操作。先配置隔离测试库并完成迁移演练。应用会按 Properties 格式读取工作目录下的 `.env`；运行环境也可单独注入 `SMBMS_DB_PASSWORD`，其优先级高于 `.env`。应用不使用数据库 root 账号。

```sh
# 构建机：不安装 Node.js 或 npm
mvn -v
mvn clean verify
mvn dependency:tree
jar tf target/supermarket-system.jar | grep -E 'BOOT-INF/(classes/(templates|static)/|lib/(jetty|tomcat|jasper))'
```

检查输出中有内嵌 Jetty、模板与本地资源，无 Tomcat、Jasper 或旧 JSP。将这个 JAR 复制到运行环境，无需复制源码、`frontend/` 或 Maven 仓库。

```sh
# 运行机：在 JAR 所在目录执行，先确认数据库已就绪，并配置 .env 或业务密码环境变量
java -jar supermarket-system.jar
```

浏览器打开 `http://localhost:8080/`，从登录到退出全程只访问应用的同一端口。

### 7.3 已验证结果

- `./mvnw clean verify`：7 项 MVC 回归测试通过，生成 `target/supermarket-system.jar`。检查包内有 Jetty、模板及 WebJars，无 Tomcat、Jasper、JSP 或 WAR 描述文件。
- MySQL `9.7.4.1` 隔离实例：从旧种子执行两段迁移并重置临时账号；另起全新库验证 12 个种子账号均没有默认密码，18 张订单、15 家供应商数据正常。
- 对运行中的 JAR 执行 HTTP 验收：用户分页（10/2 条）、角色筛选（3 条）、无效分页、用户/供应商/订单增删改、关联订单删除保护、权限与 CSRF、改密及注销。
- Chromium 手机视口，拦截所有站外请求：无刷新翻页和筛选可用；禁用 JavaScript 后仍可整页查询、翻页；无页面横向溢出。浏览器驱动只用于本次验收，不是项目构建或运行依赖。
