# Book-MGT · 书籍共享与交换系统

一个基于 Spring Boot 3 的服务端渲染应用：用户把自己闲置的书放上广场，与他人"以书换书"，通过申请 — 接受 — 双向确认完成交接；管理员负责分类维护、用户治理和违规举报处理。

前端不是前后端分离，页面由 Thymeleaf 直接渲染，样式与图标全部内置在 `static/vendor` 下，**不依赖任何公共 CDN**，断网也能正常打开。

## 技术栈

| 层次 | 选型 |
|---|---|
| 运行环境 | Java 17、Spring Boot 3.2.5、Maven |
| Web / 视图 | Spring MVC、Thymeleaf 3、thymeleaf-extras-springsecurity6、Bootstrap 5.3.3 + Bootstrap Icons（本地内置） |
| 安全 | Spring Security 6：表单登录、BCrypt 密码、CSRF 防护、Remember-Me、URL 级鉴权 |
| 持久层 | MyBatis-Plus 3.5.7（BaseMapper + XML 联表查询）、全局逻辑删除 |
| 连接池 | Druid 1.2.24（`druid-spring-boot-3-starter`） |
| 数据库 | MySQL 8（`utf8mb4_0900_ai_ci`），9 张表 |
| 缓存 | Spring Cache + Redis，仅缓存分类列表；Redis 不可用时自动回落 MySQL |
| 文件存储 | 本地磁盘（默认）或阿里云 OSS（`alibabacloud-oss-v2` 0.6.1） |
| 其它 | Lombok、Bean Validation |

## 功能一览

### 游客

- 浏览书籍广场、查看书籍详情
- 注册账号、登录

### 普通用户（ROLE_USER）

| 模块 | 能力 |
|---|---|
| 书籍广场 | 关键词搜索、按分类筛选、按成色筛选、三种排序（最新发布 / 成色优先 / 可交换优先）、分页 |
| 我的书架 | 发布书籍（含封面图上传）、编辑、上架 / 下架、删除 |
| 交换中心 | 发起交换申请、接受 / 拒绝他人申请、撤回自己的申请、交接确认、取消交换 |
| 个人中心 | 修改手机 / 邮箱 / 头像、修改密码 |
| 举报 | 对书籍或交换记录发起举报（附违规类型、描述、证据截图） |

### 管理员（ROLE_ADMIN）

| 模块 | 能力 |
|---|---|
| 分类管理 | 新增、删除分类（删除后可重建同名分类） |
| 用户管理 | 封禁 / 解封、授予 / 撤销管理员、删除账号 |
| 书籍管理 | 强制下架违规书籍 |
| 举报处理 | 审核通过或驳回；通过时可勾选「下架书籍 / 取消交换 / 记违规 / 封禁账号」，四项可自由组合 |
| 违规录入 | 管理员可直接录入违规记录并同步执行处置 |

### 状态流转

**书籍状态**

| 状态 | 含义 | 进入时机 |
|---|---|---|
| `AVAILABLE` | 可交换 | 新发布、下架后重新上架 |
| `EXCHANGING` | 交换中 | 作为交换标的被占用 |
| `TRADED` | 已交易 | 交换双方都确认完成 |
| `OFF_SHELF` | 下架中 | 发布人下架或被管理员强制下架 |

**交换状态**

```
申请(PENDING) ──接受──> 交接中(HANDOVER) ──双方确认──> 已完成(COMPLETED)
   │  │                    │
   │  └─拒绝──> 已拒绝(REJECTED)
   │  └─撤回──> 已取消(CANCELLED)
   └─7 天未处理──> 已失效(EXPIRED)
```

几个容易忽略的规则，实现里都有：

- 申请阶段目标书仍是 `AVAILABLE`，**允许多人同时申请同一本书**；发布人一旦接受，其余竞争申请自动置为「已拒绝」。
- 交接需要**双方各自确认**，只有两人都点了确认才算完成，两本书同时转为 `TRADED`。
- 申请默认 7 天有效，后台定时任务每 60 秒扫描一次过期申请。

## 演示账号

初始化脚本 `db/script.sql` 已内置三个账号，密码统一为 **`123456`**：

| 账号 | 密码 | 角色 | 说明 |
|---|---|---|---|
| `admin` | `123456` | ROLE_ADMIN + ROLE_USER | 可进入「系统管理」后台 |
| `zhangsan` | `123456` | ROLE_USER | 普通用户 |
| `lisi` | `123456` | ROLE_USER | 普通用户 |

同时预置了 5 个分类、6 本书（2 本可交换、1 本下架、3 本交换中）和 2 条交换记录（1 条待确认、1 条交接中），登录后就能直接走完整流程。

> 密码是 BCrypt 哈希后存库的，无法从库里反推明文，上表为初始化脚本中的原始值。

## 运行步骤

### 1. 环境要求

| 依赖 | 版本 | 是否必需 |
|---|---|---|
| JDK | 17 及以上 | 必需 |
| Maven | 3.8+ | 必需（或用 IDE 内置的） |
| MySQL | 8.x | 必需 |
| Redis | 6.x | 可选，不装也能跑 |

> 建库脚本用了 `utf8mb4_0900_ai_ci` 排序规则，MySQL 5.7 不支持，必须用 8.x。

### 2. 初始化数据库

```bash
mysql -uroot -p < db/script.sql
```

脚本开头是 `DROP DATABASE IF EXISTS book_mgt`，**会清空同名库**，在有数据的机器上执行前请先备份。

### 3. 准备本地配置

```bash
cp src/main/resources/application-dev.example.yaml \
   src/main/resources/application-dev.yaml
```

然后编辑 `application-dev.yaml`，把 MySQL 和 Redis 的密码改成自己本机的值。这个文件已在 `.gitignore` 中，不会被提交。

配置项的逐项说明、可用环境变量清单，都写在 `application-dev.example.yaml` 里，那份文件同时充当本项目的配置说明书。

### 4. 启动

```bash
# 开发模式（改模板免重启）
mvn spring-boot:run

# 或打包后运行
mvn clean package -DskipTests
java -jar target/book-mgt-1.0.0.jar
```

浏览器打开 <http://localhost:8088>，用 `admin / 123456` 登录即可看到后台入口。

### 5. 可选：启用 Redis

默认配置连 `localhost:6379`。没启动 Redis 也能正常使用——分类缓存失败时会记一条 debug 日志并回落 MySQL 查询，页面照常打开。

### 6. 可选：切换到阿里云 OSS

```bash
UPLOAD_TYPE=oss \
OSS_BUCKET_NAME=你的桶名 \
OSS_ACCESS_KEY_ID=你的AK \
OSS_ACCESS_KEY_SECRET=你的SK \
mvn spring-boot:run
```

不切换时图片存在 `UPLOAD_LOCAL_PATH`（默认 `./upload`），通过 `/uploads/**` 对外访问。

## Docker 部署（Ubuntu 虚拟机）

仓库已内置完整的容器化部署方案，一台装好 Docker 的 Ubuntu 上三条命令即可跑起来：

```bash
cp .env.example .env && vim .env    # 填四个密码和 remember-key
mkdir -p data/upload data/logs
docker compose up -d --build
```

编排包含 `app` + `mysql` + `redis` 三个服务：MySQL 和 Redis 只在内部网络，不对外暴露端口；首次启动会自动执行 `db/script.sql` 建库并写入演示数据；上传目录与日志挂载到宿主机 `data/` 下。

完整的操作步骤、防火墙配置、备份恢复和常见问题排查，见 **[部署流程.md](部署流程.md)**。

## 配置文件

四个文件分工如下，改配置前先看这张表：

| 文件 | 用途 | 是否进 Git |
|---|---|---|
| `application.yaml` | 公共配置：端口、会话、连接池、MyBatis、缓存、上传默认值 | 是 |
| `application-dev.yaml` | 本地开发，含真实密码 | **否**（已忽略） |
| `application-dev.example.yaml` | 上面那份的模板 + 完整配置说明 | 是 |
| `application-prod.yaml` | 生产部署，敏感项全部走环境变量 | 是（不含密码） |

所有值都写成 `${环境变量:默认值}`，切换环境靠 `SPRING_PROFILES_ACTIVE`，覆盖配置靠注入同名环境变量，**不需要改任何 yaml**。

常用环境变量：`SERVER_PORT`、`DB_HOST` / `DB_PORT` / `DB_NAME` / `DB_USERNAME` / `DB_PASSWORD` / `DB_POOL_MAX_ACTIVE`、`REDIS_HOST` / `REDIS_PORT` / `REDIS_PASSWORD`、`UPLOAD_TYPE` / `UPLOAD_LOCAL_PATH` / `UPLOAD_MAX_SIZE`、`OSS_*`、`LOG_DIR`、`BOOK_MGT_REMEMBER_KEY`。完整清单见 `application-dev.example.yaml` 附录 A。

## 项目结构

```
book-mgt/
├── pom.xml
├── db/
│   └── script.sql                 # 建库 + 建表 + 种子数据（一次执行）
└── src/main/
    ├── java/com/bookmgt/
    │   ├── BookMgtApplication.java
    │   ├── common/                # BizException、PageResult、7 个枚举（含中文 label）
    │   ├── config/                # 缓存、MyBatis-Plus、静态资源映射、OSS 条件装配
    │   │   └── properties/        # @ConfigurationProperties 绑定类
    │   ├── controller/            # 广场、书籍、交换、认证、个人中心、举报
    │   │   └── admin/             # 后台管理
    │   ├── dto/                   # 表单对象
    │   ├── entity/                # 6 个实体 + AuditedEntity 审计基类
    │   ├── filter/                # AccountStatusFilter：每请求校验账号状态
    │   ├── handler/               # 全局异常处理、导航菜单注入
    │   ├── mapper/                # MyBatis-Plus Mapper + 注解 SQL
    │   ├── security/              # SecurityConfig、UserPrincipal、UserDetailsService
    │   ├── service/               # 业务接口
    │   │   └── impl/              # 业务实现（含 BookWorkflowLock 并发锁）
    │   ├── utils/                 # SecurityUtils
    │   └── vo/                    # 列表/详情视图对象
    └── resources/
        ├── application*.yaml      # 见上一节
        ├── mapper/                # 联表查询 XML
        ├── static/                # css、js、vendor（Bootstrap 与图标）、演示封面
        └── templates/             # 21 个 Thymeleaf 模板，含 error/403·404·500
```

代码规模：59 个 Java 类、21 个模板、2 个 Mapper XML、9 张表。

## 数据库表

| 表 | 说明 |
|---|---|
| `user` | 用户（含封禁标记、违规次数） |
| `role` / `user_role` | 角色与用户角色关联 |
| `menu` / `role_menu` | 菜单与角色菜单关联（驱动左侧导航） |
| `category` | 书籍分类 |
| `book` | 书籍（状态、成色、封面、归属人） |
| `book_exchange` | 交换记录（双方、两本书、状态、过期时间） |
| `violation_report` | 违规举报（类型、证据、处理结果） |

所有业务表都带外键约束与组合索引，`id` / 审计字段由 `AuditedEntity` 统一管理，删除采用逻辑删除（`deleted` 标记）。

## 已知限制

- **没有单元测试**：`src/test` 为空。交换状态机和全局锁是最需要测试覆盖的部分。
- **写操作全局串行**：`BookWorkflowLock` 对 `role` 表种子行加 `SELECT ... FOR UPDATE`，把书籍/交换/分类/用户的写流程全部串行化。单机演示没问题，并发量上来会成为瓶颈，后续更适合按 `book_id` 加锁或引入乐观锁。
- **服务端渲染**：没有提供 REST API，若要接移动端或前后端分离，需要额外封装接口层。
- **单机部署**：Docker 编排只覆盖单机场景，没有做多实例负载均衡与数据库主从，横向扩展需要自行改造。
