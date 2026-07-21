# Android 记账本 App 完整开发设计

## 背景与问题

Android 端登录后出现 "forbidden" 错误，所有数据页面无法加载，多账本切换不可用。根因是所有 ViewModel 硬编码 `ledgerId = 1L`，登录后从未调用 `GET /api/v1/ledgers` 获取用户实际账本 ID，导致服务端返回 403（非该账本成员）。

本设计旨在修复核心问题并实现与 Web 端的完整功能对齐。

## 架构决策

采用 **LedgerManager 单例 + StateFlow 驱动** 方案，与现有 TokenManager 模式一致。所有需要 ledgerId 的 ViewModel 通过注入 LedgerManager 获取当前账本 ID，账本切换时 StateFlow 发射新值，各页面响应式刷新。

---

## 第一部分：核心架构 — LedgerManager + 登录流程修复

### LedgerManager（新建）

- 位置：`com.bookkeeping.app.util.LedgerManager`
- Hilt `@Singleton`，注入 `DataStore<Preferences>`
- 持久化字段：`currentLedgerId: Long`、`currentLedgerName: String`
- 对外暴露：`currentLedgerId: StateFlow<Long?>`（初始值从 DataStore 读取）
- 方法：
  - `setCurrentLedger(id: Long, name: String)` — 写入 DataStore，更新 StateFlow
  - `clear()` — 登出时清除
  - `cachedLedgers: StateFlow<List<Ledger>>` — 缓存账本列表，避免重复请求

### 登录流程修复

1. 登录/注册成功 → 存储 tokens（已实现）
2. 立即调用 `GET /api/v1/ledgers` 获取账本列表
3. 如果 DataStore 中有上次的 ledgerId 且仍在列表中 → 恢复
4. 否则 → 选第一个账本
5. 写入 LedgerManager → 导航到主页面

### ViewModel 改造（6个）

涉及：`BillListViewModel`、`BillFormViewModel`、`BillDetailViewModel`、`CategoryViewModel`、`StatisticsViewModel`、`TrashViewModel`

- 去掉硬编码 `ledgerId = 1L`
- `init` 中 collect `ledgerManager.currentLedgerId`，每次变化时重新加载数据
- `currentLedgerId == null` 时显示"请先选择账本"空状态

### App 启动流程

- 已登录 → 调用 `GET /ledgers` 刷新列表 → 确认 remembered ledger 仍有效 → 进入主页面
- 未登录 → 登录页

---

## 第二部分：多账本切换 UI

### 抽屉顶部账本选择器（AppDrawer 改造）

- 抽屉头部显示：当前账本名称 + 下拉箭头图标
- 点击弹出 `ModalBottomSheet`，列出所有账本（名称 + 类型标签：个人/共享）
- 当前账本带勾选标记
- 底部"管理账本"入口 → 导航到 LedgerScreen
- 切换时调用 `ledgerManager.setCurrentLedger(id, name)`，所有页面自动刷新

### LedgerScreen 改造

- 点击账本卡片直接切换（去掉"后续版本支持" snackbar）
- 切换后更新 LedgerManager，显示成功提示
- 新增：编辑账本（重命名，仅 owner）— 更多菜单触发
- 新增：成员管理入口（共享账本显示成员图标）

### 账本列表数据源

- LedgerManager 缓存账本列表（`cachedLedgers: StateFlow<List<Ledger>>`）
- App 启动时和创建/删除账本后刷新
- 抽屉选择器和 LedgerScreen 共享同一份数据

---

## 第三部分：账单功能增强

### 搜索与筛选 UI（BillListScreen）

- 顶部搜索栏（TextField），输入关键词搜索备注，防抖 300ms
- 筛选行：类型 chips（已有）+ 日期范围（DateRangePicker）+ 分类筛选（分类树选择器）
- 筛选条件变化时重置分页，从第一页重新加载
- 下拉刷新（SwipeRefresh）

### 附件上传（BillFormScreen）

- 表单底部"附件"区域，横向滚动缩略图
- 点击"+" → 拍照（`TakePicture`）/ 相册（`PickMultipleMedia`）
- 新建：先创建账单 → 逐个上传附件（multipart `POST .../attachments`）
- 编辑：对比新旧列表，新增上传，删除调 `DELETE .../attachments/{id}`
- 图片压缩：长边 1920px，JPEG 80%

### 账单详情页（BillDetailScreen）

- 显示附件图片，点击全屏预览（Coil 加载）
- 显示转账信息（from_account → to_account，汇率）

---

## 第四部分：统计功能增强

### StatisticsScreen 改造

- 顶部日期范围选择器（默认当月），选择后所有接口带 `start`/`end` 参数
- 饼图（按分类）：级别切换（一级/二级/三级），对应 `level` 参数
- 趋势图：粒度切换（日/周/月），对应 `granularity` 参数
- 新增对比图（CompareBar）：月度收支对比柱状图（数据已获取，补渲染）
- 排行榜（TopRank）：级别切换（一级/二级/三级）

### ViewModel 改造

- 新增状态：`dateRange`、`categoryLevel`、`trendGranularity`、`topLevel`
- 各参数变化时只重新请求对应接口（不全部刷新）

---

## 第五部分：账本成员管理

### 成员管理 BottomSheet（LedgerScreen 内）

- 共享账本卡片显示成员数量角标
- 点击成员图标 → BottomSheet：
  - 成员列表（用户名 + 角色标签 admin/member）
  - 添加成员：输入用户 ID → `POST .../members`（仅 admin）
  - 移除成员：确认对话框 → `DELETE .../members/{userId}`（仅 admin）

---

## 第六部分：分类增强

### CategoryScreen 改造

- 新增"批量添加"按钮 → 动态表单（名称 + 图标 + 父分类），一次提交 `POST .../categories/batch`（最多 50 条）
- 编辑分类：点击分类项 → 编辑对话框（名称、图标、排序）→ `PUT .../categories/{id}`

---

## 第七部分：个人资料与 OAuth

### SettingsScreen 改造

- 顶部显示真实用户信息（头像、用户名、邮箱）— `GET /auth/me`
- 修改邮箱：编辑对话框 → `PUT /auth/me`
- OAuth 绑定：GitHub / 微信按钮 → Custom Tab 跳转 `GET /auth/oauth/{provider}`

### LoginScreen 改造

- 新增 OAuth 登录按钮（GitHub / 微信）

### 其他修复

- 抽屉用户名从硬编码"用户"改为真实用户名
- 服务器地址修改后动态生效（重建 Retrofit 或动态 baseUrl）

---

## 实施阶段划分

| 阶段 | 内容 | 依赖 |
|------|------|------|
| Phase 1 | LedgerManager + 登录流程修复 + ViewModel 改造 | 无 |
| Phase 2 | 多账本切换 UI（抽屉选择器 + LedgerScreen） | Phase 1 |
| Phase 3 | 账单搜索/筛选/附件 | Phase 1 |
| Phase 4 | 统计增强（日期/粒度/对比图/级别） | Phase 1 |
| Phase 5 | 成员管理 + 分类增强 + 个人资料/OAuth | Phase 2 |

Phase 3/4/5 相互独立，可并行开发。

---

## 技术约束

- 不修改服务端代码（服务端 API 已完备）
- 保持现有架构：Hilt DI + Retrofit/Moshi + Compose + StateFlow
- 最低 SDK 24，目标 SDK 34
- 账本上下文通过 URL 路径参数传递（`/ledgers/{ledgerId}/...`），不使用 Header
