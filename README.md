# 智能财务 · 法务合同双向风控系统

用**结构化业务数据**（发票、合同金额、供应商信用分）与**非结构化合同原文**（PDF 条款）做交叉核验：发票金额进入合同付款条款的 RAG 检索上下文，由大模型输出「是否匹配 / 风险等级 / 条款页码引用」，结论落库形成可追溯的审查历史。

- 前端：Vue 3 + TypeScript + Vite + Element Plus + ECharts
- 业务后端：Spring Boot 3.2.5 + MyBatis-Plus + Spring Security(JWT) + MinIO + Flyway
- AI 后端：FastAPI + LangChain + ChromaDB + pdfplumber，兼容 DeepSeek / OpenAI 接口

---

## 目录

- [功能概览](#功能概览)
- [系统架构](#系统架构)
- [技术栈](#技术栈)
- [项目结构](#项目结构)
- [快速开始](#快速开始)
- [端口与环境变量](#端口与环境变量)
- [核心链路](#核心链路)
- [接口概览](#接口概览)
- [数据库](#数据库)
- [测试](#测试)
- [已知限制与改进方向](#已知限制与改进方向)
- [文档索引](#文档索引)

---

## 功能概览

| 模块 | 状态 | 说明 |
|---|---|---|
| 登录鉴权 | ✅ | JWT 无状态鉴权，4 类角色（ADMIN / FINANCE / LEGAL / USER），登出令牌黑名单 |
| 首页概览 | ✅ | 待审发票、合同总数、高风险预警、本月通过数 + 最近动态 |
| 供应商管理 | ✅ | 分页/模糊查询、启停、名称查重、逻辑删除、信用分 |
| 合同管理 | ✅ | PDF 上传（三重校验 + MD5 查重）、预签名预览、编号唯一、有效期状态 |
| 发票审核 | ✅ | 手工录入、价税合计服务端计算、审核流转（拒绝必填原因）、审核留痕 |
| 报销管理 | ✅ | 关联发票、单号唯一、多级审批流（财务初审 → 管理员终审，按金额阈值触发） |
| **风控分析** | ✅ | 发票 ↔ 合同交叉核验，结论落库，风险项带页码锚点 |
| AI 条款溯源 | ✅ / 需配置 | RAG 检索 + LLM 结构化输出；未配置嵌入模型时自动降级为数值比对 |
| 审查历史 / 操作审计 | ✅ | 风控记录分页联查；写操作审计（仅 ADMIN 可查） |
| 全链路追踪 | ✅ | `X-Trace-Id` 贯通 Java → Python，慢请求告警 |
| 发票 OCR | ✅ | 支持电子发票 PDF（文本层）与 PNG/JPG 图片，识别号码/日期/金额/税额/销售方并可一键回填新增表单；未配置 LLM 时使用正则 + 金额交叉校验 |
| 用户注册 / 改密 / 角色分配 | ✅ | 自助注册（默认 USER）、登录态修改密码（改密后旧令牌失效）、管理员分配角色/启停账号/重置密码 |
| 多级审批流 | ✅ | 报销单按金额自动生成审批任务：财务初审 →（金额 ≥ 阈值）管理员终审；逐级通过/拒绝、审批意见、进度时间线，任一环节拒绝即终止后续步骤 |
| 报表导出 / 消息通知 | ✅ | 发票/合同/报销/风控记录 CSV 导出（UTF-8 BOM、公式注入防护）；站内通知覆盖审批待办、审批结果与高风险预警，顶部铃铛展示未读数 |

---

## 系统架构

```mermaid
flowchart LR
    B["浏览器"] --> FE["Vue 3 · 5173"]
    FE -->|"/api/**"| JV["Spring Boot · 8080"]
    JV --> DB[("MySQL 8 · 3306<br/>9 张表")]
    JV --> MO[("MinIO · 9000<br/>contracts 桶")]
    JV -->|"WebClient · /api/v1/review"| PY["FastAPI · 8000"]
    PY --> CH[("ChromaDB 本地目录")]
    PY --> MO
    PY --> LLM["DeepSeek / OpenAI"]
    FE -->|"/minio/** 预签名"| MO
```

- Java 是业务真相源：鉴权、业务规则、文件管理、落库；
- Python 只做 AI：PDF 解析、向量检索、大模型推理，不访问业务库；
- 两侧通过统一响应结构与 snake_case 命名策略解耦（`PythonServiceConfig`）。

---

## 技术栈

| 层 | 技术 | 版本 |
|---|---|---|
| 前端 | Vue / TypeScript / Vite | 3.4 / 5.4 / 5.2 |
| UI / 图表 / PDF | Element Plus / ECharts / pdfjs-dist | 2.7 / 5.5 / 4.2 |
| 状态 / 路由 / HTTP | Pinia / vue-router / axios | 2.1 / 4.3 / 1.7 |
| 业务后端 | Spring Boot + JDK | 3.2.5 + 17 |
| ORM / 迁移 | MyBatis-Plus / Flyway | 3.5.5 / Boot 管理 |
| 安全 | Spring Security + jjwt | Boot 管理 + 0.12.5 |
| 对象存储 | MinIO SDK | 8.5.10 |
| AI 框架 | FastAPI / LangChain / ChromaDB | ≥0.115 / 0.3 / ≥0.5 |
| 数据库 | MySQL | 8.0 |
| 测试 | JUnit 5 + Testcontainers + Vitest + pytest | 1.21.3 / 1.6 |

---

## 项目结构

```text
.
├── backend-java/          # Spring Boot 业务后端
│   └── src/main/java/com/contract/riskcontrol/
│       ├── controller/    # 10 个 HTTP 入口
│       ├── service/impl/  # 9 个业务实现（含风控网关）
│       ├── mapper/        # 7 个数据访问（3 个含 @Select）
│       ├── config/        # 安全 / traceId / MinIO / WebClient / MP
│       ├── aspect/        # 接口日志 + 写操作审计
│       ├── util/          # JWT / 令牌黑名单 / 上传校验
│       └── resources/db/migration/  # Flyway V1→V3
├── backend-python/        # FastAPI AI 服务
│   └── app/
│       ├── routers/       # health / risk / pdf
│       ├── services/      # 审查编排 / RAG / LLM / 嵌入
│       └── utils/         # PDF 解析 / TTL 缓存 / trace
├── frontend/              # Vue 3 前端
│   └── src/{api,views,components,layouts,stores,router}
├── scripts/               # compose、启动脚本、建库脚本、冒烟测试
└── docs/interview/        # 面试向项目文档（事实清单到题库）
```

---

## 快速开始

### 方式一：一键启动（Windows）

```bat
scripts\start-all.bat
```

依次完成：启动 Docker 基础设施（MySQL / MinIO / CloudBeaver）→ 等待 8s → 初始化数据库 → 分别打开 Java、Python、前端三个窗口。

### 方式二：手动启动

```bash
# 1. 基础设施
cd scripts && docker compose up -d

# 2. 业务后端
cd backend-java && mvn spring-boot:run

# 3. AI 服务
cd backend-python
python -m venv venv && venv\Scripts\activate      # Windows
pip install -r requirements.txt
copy .env.example .env                            # 填写模型密钥
uvicorn app.main:app --reload --port 8000

# 4. 前端
cd frontend && npm install && npm run dev
```

访问 <http://localhost:5173>，默认账号：

| 账号 | 密码 | 角色 |
|---|---|---|
| admin | 123456 | ADMIN |
| finance | 123456 | FINANCE |
| legal | 123456 | LEGAL |

> 默认账号仅用于本地演示，生产环境请通过 `V1__init_schema.sql` 之外的渠道初始化账号并立即修改密码。

### 方式三：全栈容器

```bash
cd scripts
cp .env.example .env        # 修改 DB_PASSWORD / JWT_SECRET / MINIO 密钥
docker compose -f docker-compose.full.yml up -d --build
```

访问 <http://localhost>（Nginx 反向代理前端、`/api`、`/pyapi`、`/minio`）。

---

## 端口与环境变量

| 服务 | 端口 |
|---|---|
| 前端（开发） | 5173 |
| 前端（容器） | 80 |
| Java 后端 | 8080 |
| Python AI | 8000 |
| MySQL | 3306 |
| MinIO API / 控制台 | 9000 / 9001 |
| CloudBeaver（仅本地） | 8978 |

**Java 侧**（`application.yml`，均可用环境变量覆盖）

| 变量 | 默认值 | 说明 |
|---|---|---|
| `DB_PASSWORD` | `1234` | MySQL 口令 |
| `JWT_SECRET` | 示例串 | 启动自检要求 ≥32 字符，否则启动失败 |
| `MINIO_ENDPOINT` / `MINIO_ACCESS_KEY` / `MINIO_SECRET_KEY` | `http://localhost:9000` / `minioadmin` | 对象存储 |
| `MINIO_PUBLIC_ENDPOINT` | 空 | 浏览器可达地址，容器部署必填 |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:5173,...` | 跨域白名单 |
| `PYTHON_SERVICE_URL` | `http://localhost:8000` | AI 服务地址 |
| `APPROVAL_ADMIN_THRESHOLD` | `5000` | 报销金额达到该值追加「管理员终审」二级审批 |
| `SPRING_PROFILES_ACTIVE` | 空 | 设为 `prod` 触发严格自检 |

**Python 侧**（`backend-python/.env.example`）

| 变量 | 说明 |
|---|---|
| `OPENAI_API_KEY` / `OPENAI_API_BASE` / `OPENAI_MODEL` | 对话模型（默认 `deepseek-chat`） |
| `EMBEDDING_API_BASE` / `EMBEDDING_API_KEY` / `EMBEDDING_MODEL` | 嵌入模型，**与对话模型分开配置**（DeepSeek 不提供 embeddings） |
| `CHROMA_PERSIST_DIR` | 向量库持久化目录，默认 `./chroma_db` |
| `PDF_DOWNLOAD_TIMEOUT` / `LLM_REQUEST_TIMEOUT` / `LLM_MAX_RETRIES` | 30 / 60 / 2 秒·次 |
| `RESULT_CACHE_TTL_SECONDS` / `RESULT_CACHE_MAX_SIZE` | 1800 / 500 |

> 未配置嵌入模型时，审查会走数值降级路径（`analysis_mode=NUMERIC_FALLBACK`），功能可用但没有条款溯源。
>
> 发票 OCR：电子发票 PDF 直接使用 `pdfplumber` 文本层，无需额外依赖；PNG/JPG 图片需额外安装 `pip install pytesseract Pillow` 及 Tesseract 可执行程序（中文需 `chi_sim` 语言包）。识别时若配置了对话模型且正则缺失关键字段，会调用 LLM 做结构化补全。

---

## 核心链路

```mermaid
sequenceDiagram
    participant FE as 前端
    participant JV as Java
    participant PY as Python
    participant DB as MySQL
    FE->>JV: POST /api/risk/analyze?invoiceId&contractId
    JV->>DB: 查发票/合同/供应商
    JV->>JV: 归属与供应商一致性校验
    JV->>JV: 生成 10 分钟预签名 URL
    JV->>PY: POST /api/v1/review（snake_case + X-Trace-Id）
    PY->>PY: 结论缓存 → 索引(MD5 幂等) → 检索 Top5 → LLM
    PY-->>JV: 结论 JSON（含 analysis_mode / risks[]）
    JV->>DB: 写 t_risk_record
    JV-->>FE: 等级 + 风险项 + 页码
```

**降级策略**

| 触发条件 | 结果 |
|---|---|
| 合同未维护 PDF | `NO_CONTRACT_URL`，提示补传 |
| 未维护单次付款上限 | `MISSING_CONTRACT_LIMIT`，提示补录 |
| 索引 / 检索 / LLM 失败 | `NUMERIC_FALLBACK`，按金额比例与信用分给出结论 |
| Python 超时 / 5xx / 熔断 | `SERVICE_UNAVAILABLE` + `degraded=true`，明确告知未完成核验 |

Java 侧连续 3 次调用失败后熔断 30 秒，避免所有请求一起等待超时。

---

## 接口概览

| 前缀 | 说明 |
|---|---|
| `/api/auth/**` | 登录 / 登出 / 当前用户 |
| `/api/dashboard/**` | 首页统计与动态 |
| `/api/suppliers/**` | 供应商 CRUD（写操作限 ADMIN/FINANCE） |
| `/api/contracts/**` | 合同 CRUD + 文件上传/替换（写操作限 ADMIN/FINANCE） |
| `/api/invoices/**` | 发票录入、审核、删除；`POST /api/invoices/ocr` 上传发票识别并返回预填字段 |
| `/api/reimbursements/**` | 报销发起与审批；`GET /{id}/approvals` 审批进度，`PUT /{id}/approve` 逐级通过/拒绝 |
| `/api/risk/analyze` | 触发风控分析（ADMIN/FINANCE/LEGAL） |
| `/api/risk/records` | 风控记录分页 |
| `/api/audit-logs` | 操作审计（仅 ADMIN） |
| `/api/users/**` | 用户列表、角色分配、启停、重置密码（仅 ADMIN） |
| `/api/reports/export` | CSV 报表导出：`invoices` / `contracts` / `reimbursements` / `risk` |
| `/api/notifications/**` | 站内通知分页、未读数、单条/全部已读 |
| `/api/auth/register`、`/api/auth/password` | 自助注册（免登录）、登录态修改密码 |
| `/api/files/**` | 文件上传 / 下载 / 删除 |
| `/health`、`/api/v1/review`、`/api/v1/pdf/**`、`/api/v1/ocr/invoice` | Python 服务端点 |

- 在线接口文档：<http://localhost:8080/swagger-ui.html>、<http://localhost:8000/docs>
- 统一响应：`{ "code": 200, "message": "success", "data": ... }`（业务异常返回 HTTP 200 + 非 200 的 `code`；401/403 使用真实 HTTP 状态码）

---

## 数据库

9 张表，Flyway 管理版本（`V1` 业务表 / `V2` 审计表 / `V3` 发票审核列 / `V4` 审批任务 / `V5` 站内通知）：

```text
t_user  t_supplier  t_contract  t_invoice  t_reimbursement  t_risk_record  t_audit_log
t_approval_task  t_notification
```

```mermaid
erDiagram
    t_supplier ||--o{ t_contract : supplier_id
    t_supplier ||--o{ t_invoice : supplier_id
    t_contract ||--o{ t_invoice : contract_id
    t_invoice ||--o{ t_reimbursement : invoice_id
    t_invoice ||--o{ t_risk_record : invoice_id
    t_contract ||--o{ t_risk_record : contract_id
    t_reimbursement ||--o{ t_approval_task : reimbursement_id
    t_user ||--o{ t_notification : username
```

- 无外键约束，关联由业务代码维护；
- 业务表均为逻辑删除（`deleted`），`t_risk_record` / `t_audit_log` 为追加型；
- 金额统一 `DECIMAL(15,2)`，合同文件只存对象名，展示时生成预签名 URL。

表结构与接口细节见 [03-数据库与接口文档](docs/interview/03-数据库与接口文档.md)。

---

## 测试

```bash
# 业务后端：单元测试
cd backend-java && mvn test

# 业务后端：单元 + 集成（Testcontainers 真实 MySQL/MinIO）
cd backend-java && mvn verify -Pintegration

# AI 服务
cd backend-python && pytest -q

# 前端
cd frontend && npm run test
```

覆盖率门禁（`pom.xml`）：

| Profile | 行 | 指令 | 分支 | 附加 |
|---|---|---|---|---|
| 默认 `mvn verify` | 15% | 8% | 2% | 防回退基线 |
| `-Pintegration` | 50% | 25% | 8% | `service.impl` 包 45% |

> 说"行覆盖 50%"时必须带上"含集成测试 + `-Pintegration`"前提。

---

## 已知限制与改进方向

**当前限制**

1. 存量合同/发票的跨 MinIO 与 MySQL 多步操作仍无事务补偿（失败仅告警，可能留孤儿对象或丢结论）；新增的报销审批流与通知已使用 `@Transactional`。
2. 无数据行级权限：列表/详情接口只校验"已登录"，不校验数据归属。
3. `@Valid` 校验失败未单独映射，前端会看到"系统繁忙"（code 500）。
4. 令牌黑名单与熔断计数为进程内状态，多实例部署失效（无 Redis）。
5. `t_risk_record` 按时间排序缺少组合索引，深分页与大量审计数据未做治理。
6. 容器部署时 Nginx 未显式配置 `client_max_body_size`，大文件上传可能先被 413 拦截，需与 50MB 业务上限对齐。
7. 审批流为内置两级（财务初审 + 管理员终审，金额阈值可配），未提供图形化流程配置；通知仅站内，无邮件/短信外发；报表导出仅 CSV、单次上限 5000 条。
8. AI 主链路需真实嵌入模型配置，仓库内未做端到端准确率评测；图片 OCR 需可选安装 pytesseract/Tesseract。

**改进优先级**

事务/补偿 → 参数校验异常映射 → 数据权限 → 可观测指标与告警 → 缓存与索引优化。

---

## 文档索引

| 文档 | 内容 |
|---|---|
| [01-项目事实清单与代码地图](docs/interview/01-项目事实清单与代码地图.md) | 定位、角色、模块、目录、技术栈、真实实现清单 |
| [02-系统架构与运行机制](docs/interview/02-系统架构与运行机制.md) | 架构图、请求链路、分层与横切实现位置、配置项 |
| [03-数据库与接口文档](docs/interview/03-数据库与接口文档.md) | ER 图、表结构、接口清单、风险分析 |
| [04-核心业务时序图](docs/interview/04-核心业务时序图.md) | 5 条核心链路时序与逐步骤说明 |
| [05-关键类走读与代码质量](docs/interview/05-关键类走读与代码质量.md) | 10 个核心类、设计模式、质量清单 |
| [06-技术选型亮点与优化方案](docs/interview/06-技术选型亮点与优化方案.md) | 选型理由、5 个亮点、优化路线 |
| [07-面试题库与项目讲述稿](docs/interview/07-面试题库与项目讲述稿.md) | 讲述稿、37 道面试题、追问策略 |
| [08-项目深挖问答-AI工程化](docs/interview/08-项目深挖问答-AI工程化.md) | 对应简历问题第六部分 12 题的口述答案与边界 |

---

## 许可

本项目用于学习与演示，未附开源许可证。
