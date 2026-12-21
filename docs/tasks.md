# 智能财务/法务合同双向风控系统 - 任务清单 (WBS)

> **文档版本**: v1.0  
> **拆解原则**: 原子化提交 + 测试驱动开发 (TDD)  
> **迭代策略**: 螺旋上升，每阶段可独立验证

---

## 阶段一：环境初始化 ✅ 已完成

- [x] **Task 1.1**: 初始化 Git 仓库与项目根目录结构
  - 前置依赖: 无
  - 验收标准: 目录结构符合微服务分层规范

- [x] **Task 1.2**: 初始化 Java Spring Boot 3 项目
  - 前置依赖: Task 1.1
  - 验收标准: `mvn spring-boot:run` 启动成功，访问 `/api/health` 返回正常

- [x] **Task 1.3**: 初始化 Python FastAPI 项目
  - 前置依赖: Task 1.1
  - 验收标准: `uvicorn app.main:app --reload` 启动成功，访问 `/health` 返回正常

- [x] **Task 1.4**: 初始化 Vue 3 前端项目
  - 前置依赖: Task 1.1
  - 验收标准: `npm run dev` 启动成功，访问 `localhost:5173` 显示页面

- [x] **Task 1.5**: 配置 MySQL 数据库与连接测试
  - 前置依赖: Task 1.2
  - 验收标准: Docker MySQL 启动成功，数据库初始化脚本执行完成

- [x] **Task 1.6**: 配置 MinIO 对象存储与连接测试
  - 前置依赖: Task 1.2
  - 验收标准: MinIO Console 可访问，contracts bucket 创建成功

- [x] **Task 1.7**: 编写项目 README 与开发规范文档
  - 前置依赖: Task 1.1 ~ 1.6
  - 验收标准: 文档结构清晰，新成员可按文档完成环境搭建

---

## 阶段二：Java 数据库与基础结构

- [x] **Task 2.1**: 设计并执行数据库 DDL 脚本
  - 前置依赖: Task 1.5
  - 验收标准: 所有表创建成功，字段类型、索引、外键约束正确

- [x] **Task 2.2**: 使用 MyBatis-Plus 生成 Invoice 实体类
  - 前置依赖: Task 2.1
  - 验收标准: 实体类编译无错误，字段与数据库表一一对应

- [x] **Task 2.3**: 使用 MyBatis-Plus 生成 Contract 实体类
  - 前置依赖: Task 2.1
  - 验收标准: 实体类包含 fileUrl、fileMd5 字段

- [x] **Task 2.4**: 使用 MyBatis-Plus 生成 Supplier 实体类
  - 前置依赖: Task 2.1
  - 验收标准: 实体类包含税号、信用评分等字段

- [x] **Task 2.5**: 使用 MyBatis-Plus 生成 Reimbursement 实体类
  - 前置依赖: Task 2.1
  - 验收标准: 实体类包含状态枚举字段

- [x] **Task 2.6**: 创建 Invoice Mapper 接口与单元测试
  - 前置依赖: Task 2.2
  - 验收标准: 测试用例全部通过，日志显示 SQL 执行正确

- [x] **Task 2.7**: 创建 Invoice Service 层与单元测试
  - 前置依赖: Task 2.6
  - 验收标准: Service 层方法实现完整，单元测试覆盖率 ≥ 80%

- [x] **Task 2.8**: 创建 Invoice Controller 并用 Swagger 测试联通性
  - 前置依赖: Task 2.7
  - 验收标准: Swagger UI 成功调用所有端点

- [x] **Task 2.9**: 实现文件上传至 MinIO 的 Service
  - 前置依赖: Task 1.6, Task 2.3
  - 验收标准: 上传测试文件成功，MinIO Console 可查看文件

- [x] **Task 2.10**: 创建文件上传 Controller 并测试
  - 前置依赖: Task 2.9
  - 验收标准: Postman 上传 PDF 文件成功，返回正确的 URL 与 MD5

- [x] **Task 2.11**: 创建 Contract Service 与 Controller
  - 前置依赖: Task 2.3, Task 2.9
  - 验收标准: 创建合同时自动关联上传的 PDF 文件

- [x] **Task 2.12**: 实现多系统网关流转 Service（Java → Python）
  - 前置依赖: Task 2.7, Task 2.11, Task 1.3
  - 验收标准: 单元测试 Mock WebClient 调用成功

---

## 阶段三：Python 基础 API 与数据模型 ✅ 已完成

- [x] **Task 3.1**: 创建 Pydantic 基础数据模型
  - 前置依赖: Task 1.3
  - 验收标准: 模型可通过 Pydantic 验证，包含 RiskReviewResult、RiskReviewRequest、ApiResponse 泛型模型

- [x] **Task 3.2**: 创建 FastAPI 健康检查与配置端点
  - 前置依赖: Task 1.3
  - 验收标准: 访问 `/health`、`/config` 返回正确 JSON

- [x] **Task 3.3**: 创建风控审查路由（Mock 阶段）
  - 前置依赖: Task 3.1
  - 验收标准: POST /api/v1/review 返回 Mock 响应，pytest 测试通过

- [x] **Task 3.4**: 创建 PDF 解析 API 端点
  - 前置依赖: Task 3.2
  - 验收标准: 使用 pdfplumber 实现文本提取，POST /api/v1/pdf/parse 可用

- [x] **Task 3.5**: 集成 LangChain 与向量数据库初始化
  - 前置依赖: Task 1.3
  - 验收标准: ChromaDB 持久化初始化成功，支持文本分块与向量化

- [x] **Task 3.6**: 实现 RAG 检索功能
  - 前置依赖: Task 3.5
  - 验收标准: 合同文档索引 + 语义相似度检索，构建 LLM 上下文

- [x] **Task 3.7**: 集成大模型 API（DeepSeek/OpenAI）
  - 前置依赖: Task 3.6
  - 验收标准: System Prompt 模板 + 结构化 JSON 输出 + 异常降级

- [x] **Task 3.8**: 实现风控分析 API 端点（真实逻辑）
  - 前置依赖: Task 3.1, Task 3.6
  - 验收标准: risk_router 接入真实分析流水线，返回结构化 RiskReviewResult

- [x] **Task 3.9**: 实现完整风控分析流水线
  - 前置依赖: Task 3.4, Task 3.6, Task 3.8
  - 验收标准: PDF 解析 → RAG 检索 → LLM 推理 → 结构化输出四步联动，含异常降级回退

---

## 阶段四：前端基础路由与视图

- [x] **Task 4.1**: 配置 Vue Router 路由守卫
  - 前置依赖: Task 1.4
  - 验收标准: 访问受保护路由自动跳转登录页，支持 redirect 回跳，支持 404 兜底路由

- [x] **Task 4.2**: 创建基础布局组件（AppLayout）
  - 前置依赖: Task 4.1
  - 验收标准: 左侧侧边栏导航（可折叠）+ 顶部用户状态栏 + 面包屑，菜单与 vue-router 联动，响应式适配

- [x] **Task 4.3**: 创建登录页面与 Pinia 用户状态
  - 前置依赖: Task 4.1
  - 验收标准: 登录成功后 Token 存入 localStorage，Pinia store 统一管理认证状态

- [x] **Task 4.4**: 创建发票管理页面（对接真实 API）
  - 前置依赖: Task 4.2, Task 4.9
  - 验收标准: 搜索过滤正常，表格渲染含分页/排序，ElDialog 表单验证与提交正常，状态标签显示正确

- [x] **Task 4.5**: 创建合同管理页面（对接真实 API）
  - 前置依赖: Task 4.2, Task 4.9
  - 验收标准: 合同列表展示正常，ElUpload PDF 文件上传可用，ElSwitch 状态切换正常，详情弹窗含文件信息

- [x] **Task 4.6**: 集成 PDF.js / vue-pdf-embed 渲染组件（PdfViewer）
  - 前置依赖: Task 4.5
  - 验收标准: 支持 URL 传入、多页渲染、缩放控制、页码导航，全屏模式可用

- [x] **Task 4.7**: 创建主工作台双栏布局（RiskAnalysis）
  - 前置依赖: Task 4.4, Task 4.6
  - 验收标准: 左45%分析面板（合同信息、发票交叉比对、ElCollapse 风险项）+ 右55% PdfViewer，handleRiskItemClick 已预埋

- [x] **Task 4.8**: 集成 ECharts 风控图表
  - 前置依赖: Task 4.7
  - 验收标准: 图表渲染正常，仪表盘百分比动态更新与超支变色正常，柱状图数据对比正常，shallowRef 生命周期管理规范

- [x] **Task 4.9**: 创建 Axios 请求封装与 API 模块
  - 前置依赖: Task 1.4
  - 验收标准: 请求拦截器正常注入 Token，401/403/500 统一错误处理

---

## 阶段五：多端单模块联调

- [x] **Task 5.1**: 前端发票模块与 Java 后端联调
  - 前置依赖: Task 2.8, Task 4.4, Task 4.9
  - 验收标准: 前端可正常获取发票列表，创建发票后数据持久化成功

- [x] **Task 5.2**: 前端合同模块与 Java 后端联调
  - 前置依赖: Task 2.11, Task 4.5, Task 4.9
  - 验收标准: 合同上传成功并返回 URL，PDF 预览正常显示

- [x] **Task 5.3**: Java 与 Python 服务联调
  - 前置依赖: Task 2.12, Task 3.9
  - 验收标准: Java 调用 Python 返回正确结果

- [x] **Task 5.4**: 完整风控流程端到端测试
  - 前置依赖: Task 5.1, Task 5.2, Task 5.3
  - 验收标准: 端到端流程无报错，风控结果正确展示

- [x] **Task 5.5**: PDF 锚点定位与高亮联调
  - 前置依赖: Task 4.7, Task 5.4
  - 验收标准: 点击风险项，PDF 自动滚动到对应页并高亮

- [x] **Task 5.6**: 异常处理与用户反馈优化
  - 前置依赖: Task 5.4
  - 验收标准: 网络错误时显示友好提示，长时间操作显示 Loading

- [x] **Task 5.7**: 性能优化与日志完善
  - 前置依赖: Task 5.4
  - 验收标准: 日志格式统一，关键操作耗时可追踪

- [x] **Task 5.8**: 编写集成测试与端到端测试脚本
  - 前置依赖: Task 5.4
  - 验收标准: Java / Python / 前端单测全部通过，生成 JaCoCo 覆盖率报告（默认 `mvn verify` 为防回退基线：行 15%/指令 8%/分支 2%；`-Pintegration` 为行 ≥50%、指令 ≥25%、分支 ≥8%，Service 实现包行 ≥45%）

---

## 阶段六：工程化与安全加固（P2）✅ 已完成

- [x] **Task 6.1**: Python 异步化与 LLM 健壮性
  - 验收标准: PDF 使用 `httpx.AsyncClient` 下载、解析与 LLM 走线程池；LLM 开启 `response_format=json_object` 并带指数退避重试

- [x] **Task 6.2**: 索引幂等与结论缓存
  - 验收标准: 同一合同 + 文件 MD5 命中已有 Chroma 索引时跳过重建；LLM 结论按 `(invoiceId, contractId, fileMd5, 金额)` 缓存 30 分钟

- [x] **Task 6.3**: 可观测与审计
  - 验收标准: traceId 写入 MDC 与响应头、慢请求告警；写操作落库 `t_audit_log`；Actuator 暴露 metrics/prometheus

- [x] **Task 6.4**: 安全加固
  - 验收标准: CORS 白名单、启动期密钥强校验、上传类型/大小/PDF 魔数校验、合同文件 MD5 查重、内部短签名 URL

- [x] **Task 6.5**: 测试与 CI
  - 验收标准: Java 新增网关降级与上传校验用例、Python 新增缓存用例、前端 Vitest 角色权限用例；GitHub Actions 三端并行校验

- [x] **Task 6.6**: 容器化部署与数据库版本化
  - 验收标准: 三端 Dockerfile + Nginx 反代 + `docker-compose.full.yml` 一键拉起；Flyway baseline 管理增量表结构

- [x] **Task 6.7**: 文档对齐
  - 验收标准: README 补充可观测/安全、部署、错误码与测试命令；任务清单不再把未验证项标为已完成

---

## 统计汇总

| 阶段 | 任务数量 | 状态 |
|------|----------|------|
| 阶段一：环境初始化 | 7 | ✅ 已完成 |
| 阶段二：Java 数据库与基础结构 | 12 | ✅ 已完成 |
| 阶段三：Python 基础 API 与数据模型 | 9 | ✅ 已完成 |
| 阶段四：前端基础路由与视图 | 9 | ✅ 已完成 |
| 阶段五：多端单模块联调 | 8 | ✅ 已完成 |
| 阶段六：工程化与安全加固（P2） | 7 | ✅ 已完成 |
| **合计** | **52** | **52/52 完成** |
