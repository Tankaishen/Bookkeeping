# 记账软件设计文档

## 概述

一款支持多级分类、软删除恢复、图表统计、多方式登录的个人记账软件，支持可选的共享账本功能。

技术栈：Go（Gin + GORM + MySQL）后端 REST API + React（TypeScript + Vite + ECharts）前端，前后端分离。

## 架构设计

### 后端结构

采用经典分层架构（handler → service → repository），按功能模块分包：

```
server/
├── cmd/server/              # 入口 main.go
├── internal/
│   ├── auth/                # 认证模块（登录、注册、OAuth、JWT）
│   │   ├── handler.go
│   │   ├── service.go
│   │   └── repository.go
│   ├── bill/                # 账单模块（CRUD、软删除、恢复、附件）
│   │   ├── handler.go
│   │   ├── service.go
│   │   └── repository.go
│   ├── category/            # 分类模块（三级树形、默认预设）
│   │   ├── handler.go
│   │   ├── service.go
│   │   └── repository.go
│   ├── ledger/              # 账本模块（个人 + 共享、成员管理）
│   │   ├── handler.go
│   │   ├── service.go
│   │   └── repository.go
│   ├── statistics/          # 统计模块（图表数据聚合）
│   │   ├── handler.go
│   │   └── service.go
│   └── common/              # 公共组件
│       ├── middleware.go    # JWT 认证中间件、CORS、日志
│       ├── response.go     # 统一响应封装
│       └── errors.go       # 错误码定义
├── pkg/
│   ├── jwt/                 # JWT 生成与验证工具
│   ├── storage/             # 文件存储（本地/OSS 可切换）
│   └── cron/                # 定时任务（30天过期清理）
├── config/                  # 配置文件（yaml）
├── migrations/              # 数据库迁移文件
└── docs/                    # Swagger API 文档
```

### 前端结构

```
web/
├── src/
│   ├── api/                 # API 请求封装（Axios 实例 + 各模块接口）
│   ├── components/          # 通用组件（Layout、Modal、Toast、Cascader 等）
│   ├── pages/
│   │   ├── Login/           # 登录/注册
│   │   ├── Bills/           # 账单列表 + 新建/编辑
│   │   ├── Trash/           # 回收站
│   │   ├── Statistics/      # 统计仪表盘
│   │   ├── Categories/      # 分类管理
│   │   ├── Ledgers/         # 账本管理
│   │   └── Settings/        # 个人设置
│   ├── stores/              # Zustand 状态管理
│   ├── hooks/               # 自定义 hooks
│   ├── utils/               # 工具函数
│   └── types/               # TypeScript 类型定义
├── index.html
├── vite.config.ts
├── tsconfig.json
└── package.json
```

### 部署方式

后端编译为单二进制文件，前端构建为静态文件。后端可直接 serve 前端静态文件（单进程部署），也可通过 Nginx 反向代理分离部署。

## 数据模型

### users 表

| 字段 | 类型 | 说明 |
|------|------|------|
| id | bigint, PK, auto_increment | 主键 |
| username | varchar(50), unique, not null | 用户名 |
| email | varchar(100), unique, not null | 邮箱 |
| password_hash | varchar(255), nullable | 密码哈希（第三方登录用户可为空） |
| avatar_url | varchar(500) | 头像地址 |
| status | tinyint, default 1 | 状态（1正常 0禁用） |
| created_at | datetime | 创建时间 |
| updated_at | datetime | 更新时间 |

### user_oauths 表

| 字段 | 类型 | 说明 |
|------|------|------|
| id | bigint, PK | 主键 |
| user_id | bigint, FK → users.id | 关联用户 |
| provider | varchar(20), not null | 平台（wechat/github） |
| provider_user_id | varchar(100), not null | 平台用户ID |
| access_token | varchar(500) | 访问令牌 |
| refresh_token | varchar(500) | 刷新令牌 |
| created_at | datetime | 创建时间 |

唯一索引：(provider, provider_user_id)

### ledgers 表（账本）

| 字段 | 类型 | 说明 |
|------|------|------|
| id | bigint, PK | 主键 |
| name | varchar(100), not null | 账本名称 |
| owner_id | bigint, FK → users.id | 创建者 |
| type | varchar(20), not null | 类型（personal/shared） |
| created_at | datetime | 创建时间 |
| updated_at | datetime | 更新时间 |

### ledger_members 表

| 字段 | 类型 | 说明 |
|------|------|------|
| id | bigint, PK | 主键 |
| ledger_id | bigint, FK → ledgers.id | 账本 |
| user_id | bigint, FK → users.id | 成员 |
| role | varchar(20), not null | 角色（admin/member） |
| joined_at | datetime | 加入时间 |

唯一索引：(ledger_id, user_id)

### categories 表（分类）

| 字段 | 类型 | 说明 |
|------|------|------|
| id | bigint, PK | 主键 |
| ledger_id | bigint, FK → ledgers.id | 所属账本 |
| name | varchar(50), not null | 分类名称 |
| icon | varchar(50) | 图标标识 |
| parent_id | bigint, nullable, FK → categories.id | 父分类（null 为一级） |
| level | tinyint, not null | 层级（1/2/3） |
| type | varchar(20), not null | 类型（income/expense） |
| sort_order | int, default 0 | 排序权重 |
| is_default | tinyint, default 0 | 是否系统预设 |
| created_at | datetime | 创建时间 |

索引：(ledger_id, parent_id), (ledger_id, type)

### bills 表（账单）

| 字段 | 类型 | 说明 |
|------|------|------|
| id | bigint, PK | 主键 |
| ledger_id | bigint, FK → ledgers.id | 所属账本 |
| user_id | bigint, FK → users.id | 记录人 |
| type | varchar(20), not null | 类型（income/expense/transfer） |
| amount | decimal(12,2), not null | 金额 |
| currency | varchar(10), default 'CNY' | 币种 |
| category_id | bigint, FK → categories.id | 分类 |
| note | varchar(500) | 备注 |
| bill_date | date, not null | 账单日期 |
| source | varchar(20), default 'manual' | 来源（manual/ai/import），AI 扩展预留 |
| version | int, default 1 | 乐观锁版本号 |
| deleted_at | datetime, nullable | 软删除时间（null 表示未删除） |
| created_at | datetime | 创建时间 |
| updated_at | datetime | 更新时间 |

索引：(ledger_id, deleted_at, bill_date), (ledger_id, category_id), (user_id, bill_date)

### bill_attachments 表

| 字段 | 类型 | 说明 |
|------|------|------|
| id | bigint, PK | 主键 |
| bill_id | bigint, FK → bills.id | 关联账单 |
| file_url | varchar(500), not null | 文件地址 |
| file_name | varchar(200) | 文件名 |
| file_size | bigint | 文件大小（字节） |
| mime_type | varchar(100) | MIME 类型 |
| created_at | datetime | 创建时间 |

### transfers 表（转账详情）

| 字段 | 类型 | 说明 |
|------|------|------|
| id | bigint, PK | 主键 |
| bill_id | bigint, FK → bills.id, unique | 关联账单 |
| from_account | varchar(100) | 转出账户 |
| to_account | varchar(100) | 转入账户 |
| exchange_rate | decimal(10,6), default 1 | 汇率 |

### operation_logs 表

| 字段 | 类型 | 说明 |
|------|------|------|
| id | bigint, PK | 主键 |
| ledger_id | bigint | 账本 |
| user_id | bigint | 操作人 |
| action | varchar(20), not null | 操作（create/update/delete/restore） |
| target_type | varchar(20) | 目标类型（bill/category/ledger） |
| target_id | bigint | 目标ID |
| detail | json | 变更详情 |
| created_at | datetime | 操作时间 |

索引：(ledger_id, created_at)

## API 设计

基础路径：`/api/v1`，认证方式：`Authorization: Bearer <JWT>`

统一响应格式：

```json
{
  "code": 0,
  "message": "success",
  "data": {}
}
```

错误时 code 非零，message 为具体错误描述。

### 认证模块 /api/v1/auth

| 方法 | 路径 | 说明 | 认证 |
|------|------|------|------|
| POST | /register | 注册 | 否 |
| POST | /login | 登录，返回 access_token + refresh_token | 否 |
| POST | /refresh | 刷新 token | 否 |
| GET | /oauth/:provider | 发起第三方登录（302 重定向） | 否 |
| GET | /oauth/:provider/callback | OAuth 回调 | 否 |
| GET | /me | 获取当前用户信息 | 是 |
| PUT | /me | 更新个人信息 | 是 |

### 账本模块 /api/v1/ledgers

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | / | 获取我的账本列表 |
| POST | / | 创建账本 |
| GET | /:id | 账本详情 |
| PUT | /:id | 更新账本（仅 admin） |
| DELETE | /:id | 删除账本（仅 owner） |
| GET | /:id/members | 成员列表 |
| POST | /:id/members | 邀请成员（仅 admin） |
| DELETE | /:id/members/:userId | 移除成员（仅 admin） |

### 分类模块 /api/v1/ledgers/:ledgerId/categories

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | / | 获取分类树（?type=income/expense） |
| POST | / | 创建分类 |
| PUT | /:id | 更新分类 |
| DELETE | /:id | 删除分类（有子分类或关联账单时拒绝） |

### 账单模块 /api/v1/ledgers/:ledgerId/bills

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | / | 账单列表（分页 + 筛选：日期范围、分类、类型、关键词） |
| POST | / | 创建账单 |
| GET | /:id | 账单详情 |
| PUT | /:id | 更新账单（乐观锁校验 version） |
| DELETE | /:id | 软删除 |
| POST | /:id/restore | 恢复已删除账单 |
| GET | /trash | 回收站列表 |
| DELETE | /trash | 清空回收站（彻底删除） |
| POST | /:id/attachments | 上传附件（multipart/form-data） |
| DELETE | /:id/attachments/:attachId | 删除附件 |

### 统计模块 /api/v1/ledgers/:ledgerId/statistics

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | /summary | 总览（总收入、总支出、结余，?start=&end=） |
| GET | /by-category | 按分类聚合（饼图数据，?type=&start=&end=） |
| GET | /trend | 收支趋势（?granularity=day/week/month&start=&end=） |
| GET | /compare | 月度收支对比（柱状图数据） |
| GET | /top | Top N 分类排行（?type=&limit=&start=&end=） |

多币种说明：v1 阶段统计按原始币种聚合，接口支持 `?currency=CNY` 筛选特定币种。不做自动汇率转换（避免引入外部汇率 API 依赖）。转账记录中的 exchange_rate 仅作为备忘记录。后续版本可接入汇率服务实现统一换算。

## 认证与授权

### JWT 策略

- access_token 有效期 2 小时，refresh_token 有效期 7 天
- 密码使用 bcrypt 哈希存储
- JWT payload 包含 user_id、username、过期时间

### OAuth 流程

GitHub：标准 OAuth2 授权码流程，重定向到 GitHub 授权页 → 回调获取 code → 换取 access_token → 获取用户信息 → 创建/关联本地账户。

微信：微信开放平台网站应用 OAuth2，流程类似，需扫码授权。

### 权限模型

- 个人账本：仅本人可访问
- 共享账本：owner 为 admin，被邀请者为 member
- admin：管理成员、编辑账本设置、删除账本
- member：增删改账单和分类，不能管理成员或删除账本
- 所有接口通过中间件校验用户是否为目标账本的成员

## 共享账本同步策略

- 乐观锁：bills 表 version 字段，更新时 WHERE version = ?，不匹配返回 409 Conflict
- 操作日志：所有增删改记录到 operation_logs，支持审计追溯
- 不做实时推送（v1）：用户刷新或重新进入页面时拉取最新数据
- 后续扩展：可加 SSE/WebSocket 实现实时通知

## 软删除与定时清理

- 删除账单时设置 deleted_at = NOW()，数据仍保留在数据库
- 回收站接口查询 deleted_at IS NOT NULL 的记录
- 恢复操作将 deleted_at 置为 NULL
- 定时任务（cron）：每天凌晨 2:00 执行，永久删除 deleted_at 超过 30 天的账单及其附件
- 彻底删除时同时清理关联的附件文件（从存储中移除）

## 前端页面设计

### 页面路由

| 路径 | 页面 | 说明 |
|------|------|------|
| /login | 登录/注册 | 账号密码 + 微信/GitHub 按钮 |
| /bills | 账单列表 | 时间线流水，筛选、搜索、分页 |
| /bills/new | 新建账单 | 表单：类型、金额、分类级联、日期、备注、附件、币种 |
| /bills/:id/edit | 编辑账单 | 同新建表单 |
| /trash | 回收站 | 已删除账单，恢复/彻底删除 |
| /statistics | 统计仪表盘 | 图表组合展示 |
| /categories | 分类管理 | 树形展示，增删改排序 |
| /ledgers | 账本管理 | 切换、创建、邀请成员 |
| /settings | 个人设置 | 修改密码、绑定第三方账号 |

### 图表设计（ECharts）

统计页包含以下图表组件：

- 概览卡片：本月收入、支出、结余，同比/环比变化百分比
- 环形图：按分类展示支出/收入占比，支持下钻（一级 → 二级 → 三级）
- 折线图：按日/周/月切换的收支趋势，支持日期范围选择器
- 柱状图：月度收入 vs 支出对比
- 横向条形图：支出/收入 Top 10 分类排行
- 日历热力图：按天展示消费金额深浅

所有图表支持按账本、日期范围、收支类型筛选。

### 交互规范

- 账单列表默认分页（每页 20 条）
- 分类选择使用级联选择器（Cascader），三级联动
- 附件上传支持拖拽，显示缩略图预览
- 全局 Toast 提示成功/错误
- 响应式布局，适配移动端浏览器
- 路由守卫：未登录跳转 /login

## AI 扩展预留

当前版本不实现 AI 功能，但数据模型和接口设计预留扩展点：

- bills.source 字段：区分 manual（手动）/ ai（AI 生成）/ import（导入）
- 未来可增加 ai_confidence 字段存储 AI 识别置信度
- 统计模块可独立扩展 AI 分析接口（如智能分类建议、异常消费提醒）
- 后端模块化设计使得新增 AI service 不影响现有模块

## 默认分类预设

系统初始化时为每个新账本创建以下默认分类：

支出：餐饮（早餐/午餐/晚餐/零食/饮料）、交通（公交/地铁/打车/加油/停车）、购物（日用品/服饰/数码/家居）、居住（房租/水电/物业/维修）、娱乐（电影/游戏/旅行/运动）、医疗（挂号/药品/体检）、教育（书籍/课程/培训）、其他

收入：工资、奖金、兼职、投资（股票/基金/利息）、红包、报销、其他

## 技术选型汇总

| 层面 | 技术 | 说明 |
|------|------|------|
| 后端框架 | Gin | 高性能 HTTP 框架 |
| ORM | GORM | Go 主流 ORM，支持迁移 |
| 数据库 | MySQL 8.0+ | 主数据存储 |
| 认证 | JWT (golang-jwt) | 无状态认证 |
| 密码哈希 | bcrypt | 安全存储 |
| 定时任务 | robfig/cron | 过期数据清理 |
| 文件存储 | 本地磁盘（可切换 OSS） | 图片附件 |
| API 文档 | Swagger (swaggo) | 自动生成 |
| 前端框架 | React 18 + TypeScript | UI 框架 |
| 构建工具 | Vite | 快速开发构建 |
| 图表 | ECharts | 丰富图表类型 |
| 状态管理 | Zustand | 轻量状态管理 |
| HTTP 客户端 | Axios | 请求封装 |
| UI 组件库 | Ant Design | 企业级组件 |
| 路由 | React Router v6 | 前端路由 |
