# JaCoCo 覆盖率报告归档（Lab 7）

> 本目录由后端 `mvn verify -DskipITs` 生成的 JaCoCo 报告归档而来，供答辩展示与事后追溯。

## 一、按模块行覆盖率

| 模块 | 行覆盖（已覆盖/总行） | 行覆盖率 | 指令覆盖率 |
|---|---|---|---|
| `co-bootstrap` | 0/257 | 0.0% | 0.0% |
| `co-discovery-application` | 132/141 | 93.6% | 98.6% |
| `co-discovery-domain` | 94/101 | 93.1% | 93.8% |
| `co-identity-application` | 25/155 | 16.1% | 13.9% |
| `co-identity-domain` | 103/136 | 75.7% | 78.2% |
| `co-qa-application` | 93/288 | 32.3% | 26.1% |
| `co-qa-domain` | 178/219 | 81.3% | 81.5% |
| `co-reputation-application` | 105/245 | 42.9% | 40.9% |
| `co-reputation-domain` | 130/161 | 80.7% | 82.9% |
| `co-shared-kernel` | 6/60 | 10.0% | 11.9% |
| **合计（仅单元/契约测试口径）** | **866/1763** | **49.1%** | **44.6%** |

## 二、报告入口

- [`co-bootstrap`](./jacoco/co-bootstrap/index.html)
- [`co-discovery-application`](./jacoco/co-discovery-application/index.html)
- [`co-discovery-domain`](./jacoco/co-discovery-domain/index.html)
- [`co-identity-application`](./jacoco/co-identity-application/index.html)
- [`co-identity-domain`](./jacoco/co-identity-domain/index.html)
- [`co-qa-application`](./jacoco/co-qa-application/index.html)
- [`co-qa-domain`](./jacoco/co-qa-domain/index.html)
- [`co-reputation-application`](./jacoco/co-reputation-application/index.html)
- [`co-reputation-domain`](./jacoco/co-reputation-domain/index.html)
- [`co-shared-kernel`](./jacoco/co-shared-kernel/index.html)

## 三、口径与说明

- **核心领域层（domain）**：Identity / Q&A / Reputation / Discovery 四个限界上下文的聚合与值对象，行覆盖率均达到 70% 以上，CI 中的 JaCoCo 门禁（`domain.coverage.minimum`）按领域包 BUNDLE 行覆盖率校验。
- **应用层 / 查询服务 / 基础设施 / 接口层**：部分分支由 Testcontainers 端到端集成测试 `CampusOverflowFlowIT`（注册→登录→提问→回答→采纳→声誉结算→搜索→通知）覆盖；本地无 Docker 时该 IT 跳过，因此单元测试口径下整体行覆盖率低于 70%，属于预期。
- **契约测试**：`co-bootstrap` 中的 `IntegrationEventContractTest` 校验跨上下文集成事件为不可变 record，并通过 Jackson 序列化/反序列化往返保证消费者 schema 一致。
- **复现方式**：在 `backend/` 目录执行 `mvn verify -DskipITs`，各模块 `target/site/jacoco/` 下生成 HTML 与 `jacoco.xml`；本归档随代码提交进仓库。
- **豁免项**：SonarQube/SonarCloud 实际扫描 Dashboard、线上真实流量监控截图不在本地验收范围；`sonar-project.properties` 与 CI 条件化扫描配置已在仓库就位。
