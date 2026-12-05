# Book-MGT · 书籍共享与交换系统

基于 Spring Boot 3.2.5、Thymeleaf 与 MyBatis-Plus 的书籍共享与交换系统。页面由服务端渲染，数据存 MySQL 8，分类列表用 Redis 缓存，图片默认存本地，也可切换到阿里云 OSS。

运行需要 Java 17 和 MySQL 8，构建使用 Maven；Redis 可选，连不上时业务自动回落到 MySQL。前端样式与图标已内置在 `static/vendor` 下，浏览页面无需访问公共 CDN。

## 技术栈

| 层次 | 选型 |
|---|---|
| 运行环境 | Java 17、Spring Boot 3.2.5 |
| Web / 视图 | Spring MVC、Thymeleaf、thymeleaf-extras-springsecurity6、Bootstrap 5 + Bootstrap Icons（本地内置） |
| 安全 | Spring Security 6（表单登录、BCrypt、CSRF、Remember-Me） |
| 持久层 | MyBatis-Plus 3.5.7、Druid 连接池、MySQL 8 |
| 缓存 | Spring Cache + Redis（分类列表） |
| 文件存储 | 本地磁盘 / 阿里云 OSS（`alibabacloud-oss-v2`） |
| 构建 | Maven，产物 `target/book-mgt-1.0.0.jar` |

## 功能一览

- 账号：注册（用户名、手机号、密码）、登录、记住我、个人资料与头像、修改密码。用户名 4–20 位，密码 6–20 位，手机号为 11 位大陆号码。

- 书籍广场：游客可直接浏览；支持按书名、作者、发布人搜索，按分类和成色筛选，按最新、成色、可交换优先排序，每页 16 本。登录后不展示自己发布的书。

- 我的书架：发布、编辑、上架、下架、删除书籍。成色分 5 档（全新到六成新及以下），封面必传；只有可交换或已下架的书能编辑，有进行中交换的书不能删除。

- 交换中心：分“收到的”和“我发出的”，每页 12 条。申请时选一本自己可交换的书，对方同意后进入交接，双方各自确认一次即完成；支持拒绝、撤回、取消，申请 7 天未处理自动失效。同一本书被多人申请时，发布人接受其中一个，其余申请自动置为已拒绝。

- 举报：可举报书籍，或自己参与的交换记录，选择违规类型并可上传证据图。同一对象同时只能有一条待处理举报。

- 管理后台：数据概览、分类管理、用户管理（封禁、解封、授予或取消管理员、删除）、书籍强制下架、举报审核（下架书籍、取消交换、记违规、封号），用户、书籍、举报列表每页 15 条。

- 账号被停用后，已登录的会话在下一次请求时会被踢出并回到登录页；角色变更也会在下一次请求时即时生效。

## 运行步骤

### 1. 准备环境

- JDK 17、Maven 3.6+
- MySQL 8（库名 `book_mgt`，字符集 `utf8mb4`）
- Redis 7（可选，不启动也能跑，只是分类每次都查库）

### 2. 初始化数据库

```bash
mysql -uroot -p < db/script.sql
```

脚本会先 `DROP DATABASE IF EXISTS book_mgt` 再重建，因此**只能用于空库或本地演示**。执行后会创建 9 张表，并写入 3 个账号、5 个分类、6 本书和 2 笔交换记录。

### 3. 修改本地配置

本地配置集中在 `src/main/resources/application-dev.yaml`（`application.yaml` 里默认激活 `dev`）：

```yaml
bookmgt:
  database:
    username: root
    password: 你的密码
  redis:
    password: 你的 Redis 密码   # 没有密码就留空
  upload:
    type: local                # 本地跑建议改成 local
```

`upload.type` 默认是 `oss`，此时需要环境变量 `OSS_ACCESS_KEY_ID` 和 `OSS_ACCESS_KEY_SECRET`，否则启动会因占位符无法解析而失败。只做本地演示就改成 `local`。

### 4. 启动

方式 A，直接通过 idea 运行：

方式 B，打包后运行：

```bash
mvn clean package
java -jar target/book-mgt-1.0.0.jar
```

### 5. 访问

浏览器打开 <http://localhost:8088>。端口由 `bookmgt.server.port` 控制，默认 8088。

## 演示账号

| 账号 | 密码 | 角色 |
|---|---|---|
| admin | 123456 | 管理员 |
| zhangsan | 123456 | 普通用户 |
| lisi | 123456 | 普通用户 |

游客可查看广场和书籍详情。建议使用不同浏览器分别登录。
`lisi` 已向 `zhangsan` 的《算法从这里开始》发出交换申请，`zhangsan` 登录后可在交换中心同意，之后两人各自确认交接即可完成。
`admin` 与 `zhangsan` 之间有一笔交接中的交换，还可在后台演示分类维护、用户封禁、书籍下架和举报处理。
这些账号和数据仅用于本地演示。

## 从源码构建

使用 Java 17 和 Maven，进入项目目录执行：

```bash
mvn clean package
```

构建产物为 `target/book-mgt-1.0.0.jar`。首次构建需要下载 Maven 依赖。

## 项目结构

```
book-mgt/
├── db/script.sql                 建库建表 + 演示数据
├── pom.xml
└── src/main/
    ├── java/com/bookmgt/
    │   ├── BookMgtApplication.java   入口，开启缓存、定时任务、Mapper 扫描
    │   ├── common/                   业务异常、分页结果、枚举
    │   ├── config/                   Druid/MyBatis-Plus/Redis 缓存/OSS/静态资源映射
    │   ├── controller/               广场、书籍、交换、举报、个人中心
    │   ├── controller/admin/         管理后台
    │   ├── dto/ vo/                  表单对象与视图对象
    │   ├── entity/					  实体
    │   ├── mapper/                   Mapper
    │   ├── filter/                   过滤器
    │   ├── handler/                  全局异常处理、导航数据
    │   ├── security/                 Spring Security 配置与用户主体
    │   └── service/                  业务接口与实现
    └── resources/
        ├── application.yaml         公共配置
        ├── application-dev.yaml     本地账号密码、OSS 配置
        ├── mapper/*.xml             广场、书架、交换列表的联表 SQL
        ├── static/                  CSS、JS、内置 vendor
        └── templates/               Thymeleaf 页面
```

## 配置说明

所有可调项都挂在 `bookmgt` 前缀下，并支持用环境变量覆盖（Spring Boot 松散绑定，`.` 换成 `_` 并大写）：

| 配置项 | 环境变量示例 | 默认值 |
|---|---|---|
| `bookmgt.server.port` | `BOOKMGT_SERVER_PORT` | 8088 |
| `bookmgt.database.host/port/dbname` | `BOOKMGT_DATABASE_HOST` 等 | localhost / 3306 / book_mgt |
| `bookmgt.database.username/password` | `BOOKMGT_DATABASE_USERNAME`、`BOOKMGT_DATABASE_PASSWORD` | root / 空 |
| `bookmgt.redis.host/port/password/database` | `BOOKMGT_REDIS_HOST` 等 | localhost / 6379 / 空 / 0 |
| `bookmgt.upload.type` | `BOOKMGT_UPLOAD_TYPE` | local |
| `bookmgt.upload.local-path` | `BOOKMGT_UPLOAD_LOCAL_PATH` | ./upload |
| `bookmgt.aliyun.oss.*` | `BOOKMGT_ALIYUN_OSS_BUCKET_NAME` 等 | 见 `application.yaml` |

“记住我”的签名密钥读取 `BOOK_MGT_REMEMBER_KEY`，不设置时每次启动随机生成，重启后已勾选“记住我”的会话全部失效。固定部署时应写死一个长随机串：`openssl rand -base64 32`。

## 图片存储

默认使用本地存储，图片按 `covers`、`avatars`、`evidence` 分目录写入 `upload`，通过 `/uploads/**` 访问，数据库只保存图片地址。仅接受 JPG、JPEG、PNG、WEBP，单张不超过 2MB，并会校验文件头与内容类型是否一致。浏览器上传时会先做一次预览。文件名为 UUID，事务回滚会清理已上传的图片，替换封面或头像时在事务提交后删除旧图。

切换到阿里云 OSS 需要设置 `upload.type: oss`，并补齐存储桶与凭据：

```yaml
upload:
  type: oss
aliyun:
  oss:
    endpoint: https://oss-cn-beijing.aliyuncs.com
    region: cn-beijing
    bucket-name: 你的存储桶
    access-key-id: 你的 AK
    access-key-secret: 你的 SK
```

- `endpoint` 带不带 `https://` 都可以，代码会自动补全。
- 图片访问地址为 `https://{bucket}.{endpoint 域名}/{key}`，存储桶需开启公共读，否则页面上的图片会 403。
- 切换存储方式后，历史图片仍按数据库里保存的旧地址访问，不会自动迁移。

## 缓存与定时任务

- 分类列表缓存 10 分钟，缓存名 `category`，键前缀 `book-mgt:`。分类新增、修改、删除会清空整个缓存。Redis 连接失败或超时只记一条 debug 日志，业务自动改用 MySQL，不影响页面打开。

- 后台任务在启动 30 秒后开始，每 60 秒扫描一次超时的交换申请（申请后 7 天未处理），将其置为已失效并释放占用的书籍。

## 安全与并发

- 表单登录，密码 BCrypt 存储；CSRF 默认开启，Thymeleaf 表单自动携带 token，登录成功后轮换会话 ID 与 CSRF token。
- Session 30 分钟超时，Cookie 设置 `HttpOnly` 与 `SameSite=Lax`；错误页不返回异常详情。
- 权限规则：`/admin/**` 需要 `ROLE_ADMIN`，广场与书籍详情对游客开放，其余请求需登录；越权访问返回 403。
- 账号状态过滤器在每次请求时重新读取用户，被停用则立即注销并跳转 `/login?disabled`，角色变更也会同步到当前会话。
- 交换、书籍、分类、封禁等跨表操作统一先对 `role` 表中的种子行加 `SELECT ... FOR UPDATE`，把并发流程串行化，避免同一本书被重复占用。

## 主要路由

| 路径 | 说明 | 权限 |
|---|---|---|
| `GET /`、`GET /books/{id}` | 书籍广场、书籍详情 | 游客 |
| `GET /login`、`GET /register`、`POST` 同名 | 登录、注册 | 游客 |
| `GET /my/books`、`/my/books/new`、`/my/books/{id}/edit` | 我的书架、发布、编辑 | 登录 |
| `POST /my/books/{id}/{on-shelf\|off-shelf\|delete}` | 上架、下架、删除 | 登录 |
| `GET /exchanges`、`/exchanges/new` | 交换中心、发起申请 | 登录 |
| `POST /exchanges/{id}/{accept\|reject\|withdraw\|confirm\|cancel}` | 同意、拒绝、撤回、确认、取消 | 登录 |
| `GET /reports/new`、`POST /reports` | 举报表单与提交 | 登录 |
| `GET /profile`、`POST /profile`、`POST /profile/password` | 个人资料、修改密码 | 登录 |
| `/admin`、`/admin/{categories\|users\|books\|reports}` | 管理后台各页 | 管理员 |

## 数据库

9 张表：`user`、`role`、`menu`、`user_role`、`role_menu`、`category`、`book`、`book_exchange`、`violation_report`。

- 所有业务表带 `create_user`、`create_at`、`update_user`、`update_time`、`deleted` 审计字段，删除为逻辑删除（`deleted = 1`）。
- `category` 用生成列 `active_name` 保证“未删除的分类名唯一”，删除后可以重建同名分类。
- `book.status`：`AVAILABLE` 可交换、`EXCHANGING` 交换中、`TRADED` 已交易、`OFF_SHELF` 下架中。
- `book_exchange.status`：`PENDING` 待确认、`HANDOVER` 交接中、`COMPLETED` 已完成、`REJECTED` 已拒绝、`CANCELLED` 已取消、`EXPIRED` 已失效。
- 权限走 `user_role` + `role_menu` 两张关联表，菜单按角色过滤后渲染左侧导航。

## Docker 部署

打包成镜像部署到虚拟机的过程见 `部署过程.md`，内含 Dockerfile、`docker-compose.yml`、启动验证与排错清单。

需要注意的是：容器里通过 `SPRING_PROFILES_ACTIVE=prod` 跳过 `application-dev.yaml`，所有连接信息改由 `BOOKMGT_*` 环境变量注入；MySQL 主机名要写服务名 `mysql`，本地存储挂载点需与应用内的 `local-path` 保持一致。
