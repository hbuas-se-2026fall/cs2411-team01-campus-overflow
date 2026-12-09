# CampusOverflow · 校园问答社区（软件工程贯穿项目）

基于 **Spring Boot 3 + Java 21 + Maven 多模块（DDD 限界上下文）** 与 **React 18 + TypeScript + Vite** 的课程贯穿项目：
学生可注册登录、提问 / 回答 / 投票 / 评论 / 采纳，系统按事件异步结算声誉、发放徽章、发起悬赏，并提供搜索、相关问题与通知。

> 本仓库为结课作业交付：以**本地可运行 + GitHub 仓库展示完整**为准；`compose` / Dockerfile / CI / 监控配置作为占位与流水线演示入库，不要求真实上线、域名、SSH 部署或线上监控截图。

## 1. 五分钟跑起来

```bash
# 1) 起中间件（需要 Docker）
docker compose -f deploy/docker-compose.yml up -d mysql redis

# 2) 后端：编译并跑单元 / 契约测试
cd backend && mvn clean test

# 3) 启动后端（dev profile）
mvn spring-boot:run -pl co-bootstrap -Dspring-boot.run.profiles=dev

# 4) 前端
cd ../frontend && npm install && npm run dev      # http://localhost:5173
```

接口文档（后端启动后）：http://localhost:8080/swagger-ui.html
接口集合：[`docs/api/campus-overflow.postman_collection.json`](docs/api/campus-overflow.postman_collection.json)

## 2. 工程结构

### 后端（`backend/`，27 个 Maven 模块）

按 DDD 限界上下文物理分包，每个上下文内部分 `domain / application / infrastructure / interfaces` 四层：

| 模块 | 职责 |
| --- | --- |
| `co-shared-kernel` | 领域异常、Actor / Role、事件契约、分页、UTC 时间、脱敏等共享内核 |
| `co-identity` | 注册、登录、课程、角色与认证授权（参考实现） |
| `co-qa` | 提问、回答、投票、评论、采纳等问答核心业务 |
| `co-reputation` | 声誉账本、徽章、悬赏、对账、排行榜 |
| `co-discovery` | 搜索、相关问题、@提及解析、通知投影 |
| `co-bootstrap` | 装配各上下文、启动入口、发件箱中继、安全链、全局异常处理 |

### 前端（`frontend/`，React 18 + TS + Vite）

页面：登录 / 注册、问题列表与搜索、问题详情（投票 / 采纳 / 评论）、提问、排行榜、个人声誉档案（积分 / 徽章 / 流水）、通知；
组件：悬赏弹窗（`BountyDialog`）、Markdown 编辑器（`MarkdownEditor`，支持 @昵称补全）、全局提示（`Toasts`）。

## 3. 质量门禁（CI 全绿才可合并）

| 环节 | 命令 / 校验 |
| --- | --- |
| 单元 / 契约测试 | `cd backend && mvn test`（领域 + 应用层 + 事件契约测试） |
| 覆盖率门禁 | `mvn verify -DskipITs`：四个 domain 包 BUNDLE 行覆盖率 ≥ `domain.coverage.minimum`（0.70） |
| 架构约束 | `mvn test -pl co-bootstrap -am -Dtest=ArchitectureTest`（ArchUnit FF-1~FF-6） |
| 静态检查 | 后端 Checkstyle（`mvn -f backend/pom.xml validate`）；前端 ESLint + Prettier `format:check` |
| 前端类型 / 构建 | `cd frontend && npm run typecheck && npm run build` |
| 端到端集成测试 | `mvn verify`（Testcontainers 拉起 MySQL + Redis，`CampusOverflowFlowIT` 覆盖注册→登录→提问→回答→采纳→声誉结算→搜索→通知；本地无 Docker 时跳过） |

CI 流水线见 [`.github/workflows/ci.yml`](.github/workflows/ci.yml)：后端验证 → 前端构建 → 镜像构建推送 → 条件化 SSH 部署（未配置凭证则跳过）。

## 4. 测试与覆盖率归档

- 测试：21 个单元 / 契约测试类 + 1 个 Testcontainers 端到端集成测试；跨上下文集成事件契约测试 `IntegrationEventContractTest` 校验事件为不可变 record 并通过 Jackson 序列化往返。
- JaCoCo HTML / XML / CSV 报告归档于 [`docs/coverage/`](docs/coverage/README.md)，含分模块行 / 指令覆盖率、口径说明与复现方式。

## 5. 交付物地图

| 类别 | 位置 |
| --- | --- |
| 团队章程 / 分支保护 / 评审清单 | [`docs/team/`](docs/team/)、[`docs/review/code-review-checklist-v1.0.md`](docs/review/code-review-checklist-v1.0.md) |
| 用户故事地图 / Product Backlog / 追溯矩阵 / Gherkin | [`docs/backlog/`](docs/backlog/)（15 个 `*.feature` 验收标准） |
| 事件风暴 / 上下文映射 / 统一语言术语表 | [`docs/domain/`](docs/domain/) |
| 架构决策记录（ADR） | [`docs/adr/`](docs/adr/) |
| 覆盖率报告归档 | [`docs/coverage/`](docs/coverage/README.md) |
| 迭代回顾 / 站会纪要 / 看板快照 | [`docs/retro/`](docs/retro/)、[`docs/meetings/`](docs/meetings/)、[`docs/team/kanban-board.md`](docs/team/kanban-board.md) |
| 运维手册 / 部署编排 / 监控告警 | [`docs/ops/`](docs/ops/)、[`deploy/`](deploy/)（compose、前后端 Dockerfile、nginx、Prometheus、Grafana） |
| 接口集合 | [`docs/api/`](docs/api/) |
| 进度审计 / 错误码约定 | [`docs/audit/`](docs/audit/)、[`docs/错误码.md`](docs/错误码.md) |

## 6. 关键设计约定

- **分层方向**：依赖只能由外向内（interfaces → application → domain），领域层不出现 Spring / JPA / Jackson 等框架注解；跨上下文只经对方 `*-api` 发布语言或集成事件。
- **业务规则内聚**：聚合 / 值对象保护不变式，应用服务只做编排与事务边界；积分 / 计数使用整型，时间显式 UTC。
- **异步幂等**：领域事件先落 `outbox_event`，由中继投递；账本按 `(event_id, user_id, reason)` 幂等，避免重复加分。
- **输入与安全**：外部输入校验，Markdown 经 OWASP sanitizer 净化，CSRF 防护链保持开启，不拼接 SQL。

## 7. 常见坑

| 现象 | 原因 / 处置 |
| --- | --- |
| 声誉不变化 | 声誉异步结算：事件先落 `outbox_event`，由中继投递；检查记录的 `last_error` 字段 |
| 中文搜索没结果 | 需使用 compose 里的 MySQL（`ngram_token_size=2`）；自建库对照参数 |
| 事件重复导致加分两次 | 消费端幂等：账本唯一键 `(event_id, user_id, reason)` 或 `processed_event` 表 |
| 覆盖率未达门禁 | 优先补核心领域逻辑测试；应用层 / 基础设施分支由端到端集成测试覆盖（见覆盖率 README 口径） |
