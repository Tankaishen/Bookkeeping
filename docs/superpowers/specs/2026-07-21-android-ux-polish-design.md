# Android 记账本 App 体验完善与缺陷修复设计

## 背景与问题

用户在使用过程中反馈了横跨四个区域共 11 项问题。经排查，这些问题可归纳为：一类是贯穿性的"数据变更后界面不刷新"状态同步缺陷（同时表现为"编辑账单后不及时呈现"和"删除账单后账单仍在"）；其余为分类选择器、统计界面、分类管理、账单批量操作四个区域各自的交互与体验问题。

问题清单：

一、记一笔
1. 分类选择器"只加载一部分分类"（实为父级/无子级分类选不到造成的错觉，数据未丢失）
2. 父分类不可选，只能选二级分类（Web 端任意层级可选）
3. 编辑账单保存后，需返回上级再进入才能看到修改

二、统计界面
1. 切换任何标签（如收支趋势的日/周/月）都会整屏重载全部接口，等待时间长
2. 分类占比/Top 排行切到无数据的层级（如三级）时，图表连同层级切换按钮一起消失，无法切回

三、分类管理
1. 添加分类只能填名称，缺少 Web 端的图标/父级/排序字段
2. 单个添加与批量添加两个按钮图标相同、无文字，无法区分
3. 批量添加默认弹出 3 个输入框，期望默认只有 1 个

四、账单
1. 删除账单确认后账单仍在列表中（实为删除成功但列表未刷新）
2. 缺少长按删除、批量删除功能

## 架构决策

**"数据变更后刷新"采用页面生命周期驱动（ON_RESUME）方案。** 账单列表页与账单详情页在页面回到前台时重新加载数据。该方案对"新建→返回列表""编辑→返回详情/列表""删除→返回列表"三种场景统一生效，无需引入额外的事件总线或跨 ViewModel 通信，接线最简单、最不易遗漏。代价是未发生修改的返回也会触发一次轻量重拉，对记账类应用可以接受。

其余各区域在现有 Clean 架构（data/domain/presentation + MVVM + StateFlow）内修改，不引入新的架构层。

---

## 第一部分：地基 — 返回刷新机制（修复 一.3 与 四.1）

### 现状与根因

- 账单保存成功后，`BillFormScreen` 的 `onSaved` 回调仅执行 `navController.popBackStack()`（`AppNavGraph.kt:42,50`），不通知任何页面刷新。
- 账单详情页 `BillDetailViewModel` 仅在 `init` 中 `loadBill()` 一次（`BillDetailViewModel.kt:41`）。编辑入口的导航栈为 `BILLS → BILL_DETAIL → BILL_EDIT`，保存后弹回的是 `BILL_DETAIL`，其 ViewModel 复用且不会重新加载，故持续显示旧值。
- 账单列表页 `BillListViewModel` 仅在"账本切换"（`init` 中 collect `currentLedgerId`）与下拉刷新时重载。删除账单（走 `BillDetailViewModel.deleteBill()`，仅置 `isDeleted=true` 后返回）后列表不刷新，显示过期缓存，表现为"删不掉"。
- 次要缺陷：`BillDetailScreen` 从不展示 `uiState.error`，删除失败时用户无任何提示。

### 设计

**账单详情页（BillDetailScreen / BillDetailViewModel）**
- 将加载时机从"仅 init 加载一次"改为"页面每次可见时加载"。在 `BillDetailScreen` 中通过 `DisposableEffect` + `LifecycleEventObserver` 监听 `ON_RESUME`，调用 `viewModel.loadBill()`。
- `init` 中不再单独触发加载（避免与首次 ON_RESUME 重复），或保留 init 加载并在 Screen 侧对首次 resume 去重；二者择一，以实现计划为准，目标是首次进入只加载一次、其后每次返回都重载。
- 删除失败的错误信息需在详情页展示（Snackbar 或错误文本），消费现有的 `uiState.error`。

**账单列表页（BillListScreen / BillListViewModel）**
- 在 `BillListScreen` 中监听 `ON_RESUME`，调用 `viewModel.refresh()`（该方法已存在，`BillListViewModel.kt:121`，目前仅被下拉刷新使用）。
- 保留 `init` 中"账本切换时加载"的现有逻辑（账本切换发生在列表可见时，ON_RESUME 不会触发，二者互补）。
- 对首次进入页面做去重，避免 init 加载与首次 ON_RESUME 刷新重复请求（例如在 ViewModel 中记录"是否已完成首次加载"，首次 resume 时若已加载则跳过）。

### 涉及文件

- `presentation/bills/BillDetailScreen.kt`、`presentation/bills/BillDetailViewModel.kt`
- `presentation/bills/BillListScreen.kt`、`presentation/bills/BillListViewModel.kt`

### 边界情况

- 删除账单后返回：列表 ON_RESUME 刷新，被软删除的账单消失（服务端列表查询默认排除软删除记录）。
- 编辑账单后返回详情：详情 ON_RESUME 重载，显示新值；再继续返回列表时，列表 ON_RESUME 刷新，显示新值。
- 新建账单后返回列表：列表 ON_RESUME 刷新，新账单出现。
- 删除失败（如 401/403/404/500）：详情页展示错误提示，用户停留在详情页。

---

## 第二部分：记一笔 · 分类选择器（修复 一.1 与 一.2）

### 现状与根因

`CategoryPickerSheet`（`BillFormScreen.kt:259-295`）只把叶子级渲染成可点按钮：一级父分类仅为不可点的 `Text` 标题；有三级子级的二级分类本身不渲染按钮；无子级的一级分类底下没有任何按钮（彻底选不到）。Web 端使用 antd `Cascader` + `changeOnSelect`（`web/src/pages/BillForm.tsx:238`），任意层级均可选中。

"只加载一部分"的观感由两部分构成：按收支类型过滤是正常行为（服务端 type 为空时返回完整树，Android 拿全树后在 UI 按当前账单类型过滤，记支出时不显示收入分类属预期）；真正的缺陷是上述"父级/无子级分类选不到"。

### 设计（可折叠分组，用户已确认）

重写 `CategoryPickerSheet`，交互模型如下：

- **一级分类**渲染为可折叠分组行：
  - 点击**分类名称** = 直接选中该父分类（等价于 Web 的 changeOnSelect）。
  - 点击行尾的**展开/收起箭头** = 展开或收起其子级（箭头本身不触发选中）。
  - 无子级的一级分类不显示箭头，整行可点、直接选中。
- **二级分类**（展开后缩进显示）：
  - 点击名称选中该二级分类。
  - 若该二级分类还有三级子级，行尾显示箭头，点击箭头展开/收起三级；点击名称仍为选中二级本身。
  - 无子级的二级分类不显示箭头，点名称选中。
- **三级分类**（再一级缩进）：叶子节点，点名称选中。
- **默认状态**：全部收起，顶层仅显示一级分类，保持清爽。
- 展开/收起状态用 `remember { mutableStateOf(setOf<Long>()) }` 记录已展开的分类 ID。
- 选中后回调 `onSelect(id, name)`。显示名规则：选中一级或二级分类时显示其自身名称；选中三级分类时显示"二级名 > 三级名"（与现状一致）。

数据源不变：`BillFormViewModel.loadCategories()` 获取完整树，`BillFormScreen` 按当前账单类型过滤后传入（`BillFormScreen.kt:245-256`），该过滤逻辑正确，保留。

### 涉及文件

- `presentation/bills/BillFormScreen.kt`（重写 `CategoryPickerSheet`）

### 边界情况

- 某类型下没有任何分类时，弹窗内显示"暂无分类"提示（可引导用户去分类管理页添加）。
- 三级为最大深度（服务端 `validateCategoryLevel` 限制），无需处理更深层级。

---

## 第三部分：统计界面（修复 二.1 与 二.2）

### 现状与根因

- `StatisticsViewModel` 的每个 setter（`setType`/`setGranularity`/`setCategoryLevel`/`setTopLevel`/`setDateRange`，`StatisticsViewModel.kt:77-100`）都无条件调用 `loadAll()`，后者一次性重发全部 5 个接口（`summary`/`by-category`/`trend`/`compare`/`top`）。切"日→周"本只需 `trend`，却连带重拉其余 4 个。
- 全链路无缓存，且每次 `loadAll()` 置 `isLoading=true` 导致整屏 loading 闪烁。
- "分类占比"与"Top 分类"两个区块整体包在 `if (uiState.categoryStats.isNotEmpty())` / `if (uiState.topCategories.isNotEmpty())`（`StatisticsScreen.kt:65,104`）中。服务端 level=3 仅统计直接挂在三级分类的账单，无此类账单时返回空数组，导致整个区块（含用于切回层级的 FilterChip）被移除，用户被困在空层级。

### 设计

**按需加载（解决切换慢）**

将 `loadAll()` 拆分为粒度更细的加载函数，各 setter 只触发受影响的接口：

| 触发控件 | 重新加载的接口 |
|---|---|
| 收支趋势粒度（日/周/月）`setGranularity` | `getTrend` |
| 分类占比层级（一/二/三级）`setCategoryLevel` | `getByCategory` |
| Top 分类层级 `setTopLevel` | `getTop` |
| 收入/支出类型 `setType` | `getSummary` + `getByCategory` + `getTop` |
| 日期范围 `setDateRange` | 全部 5 个接口 |

（依据：`getTrend` 仅依赖日期+粒度；`getCompare` 仅依赖日期；`summary`/`byCategory`/`top` 依赖日期+类型；`byCategory` 额外依赖 `categoryLevel`，`top` 额外依赖 `topLevel`。）

**加载时保留旧数据**：各区块的 loading 不再清空已有数据、也不再触发整屏 loading。为每个区块维护独立的轻量 loading 标志（如 `trendLoading`/`categoryLoading`/`topLoading` 等），仅对应区块显示小型加载指示器，其余区块保持上一次的数据。首次进入（无旧数据）时正常显示整屏 loading。

**空数据不再消失（解决图表不见）**

- 将"一/二/三级"层级切换 `FilterChip` 移出 `isNotEmpty()` 条件块，保证无论数据是否为空，层级切换按钮始终可见、可切回。
- 数据为空时，图表区域显示"暂无数据"占位文本，而非移除整个区块。
- "分类占比"与"Top 分类"两个区块均按此处理。

### 涉及文件

- `presentation/statistics/StatisticsViewModel.kt`（拆分加载函数、分区块 loading 标志）
- `presentation/statistics/StatisticsScreen.kt`（chip 移出条件块、空状态占位、分区块 loading 指示）

### 边界情况

- 快速连续切换层级/粒度：后发请求应覆盖先发结果（可用"请求序号/最新参数校验"丢弃过期响应，避免旧数据闪现）。实现计划中明确该竞态处理方式。
- 切换账本时仍需全量重载（现有 `currentLedgerId.collect` 逻辑保留，调用全量加载）。

---

## 第四部分：分类管理（修复 三.1、三.2、三.3）

### 现状与根因

- 单个添加弹窗仅有"分类名称"一个输入框（`CategoryScreen.kt:92-105`），`parentId` 硬编码 `null`、`icon` 硬编码 `null`，且创建请求 DTO `CreateCategoryRequest`（`CategoryDtos.kt:9`）**缺少 `sort_order` 字段**。而 Web 端单个添加有名称/图标/父级/排序四项（`web/src/pages/Categories.tsx:316-349`）。服务端 `CreateCategoryInput` 完整支持 `name`/`type`/`icon`/`parent_id`/`sort_order`。
- 两个添加按钮均为 `Icons.Default.Add` 圆形 FAB、无可见文字，仅背景色不同（`CategoryScreen.kt:31-41`）。
- 批量添加弹窗初始 `listOf("", "", "")`，一打开即显示 3 个输入框（`CategoryScreen.kt:129-175`）。Web 端批量默认 1 行。

### 设计

**单个添加表单补齐字段（对齐 Web）**

将添加弹窗改为字段完整的表单（沿用 `AlertDialog` 或改为 `ModalBottomSheet` 以获得更大空间，以实现计划为准），包含：

- **名称**（必填，文本输入）
- **图标**（可选，文本输入，与 Web 一致为图标标识字符串）
- **父级分类**（可选，从当前类型（同 tab）的现有分类中选择；提供树形/分级选择器，选中父级后新分类作为其子级；服务端会自动计算 `level` 并保证不超过三级）
- **排序**（可选，数字输入，对应 `sort_order`）
- 类型沿用当前页签（支出/收入 tab），表单中以只读标签展示，不提供选择。

父级选择器交互：列出当前类型下的一级分类，点选后可继续选其二级子级（最多到二级，使新分类最深为三级）；提供"不选（顶级分类）"选项。

**DTO 补齐**：`CreateCategoryRequest` 增加 `sort_order: Int?` 字段。

**两个按钮加文字标签**

- 将两个无文字 FAB 改为带可见文字的按钮，明确区分：
  - 主按钮：**"新增分类"**（ExtendedFloatingActionButton 或带图标+文字的按钮，主色）
  - 次按钮：**"批量添加"**（带图标+文字，次要色）
- 保留二者原有点击行为（分别打开单个添加与批量添加弹窗）。

**批量添加默认 1 个输入框**

- `BatchCreateDialog` 初始状态由 `listOf("", "", "")` 改为 `listOf("")`（默认仅 1 个输入框）。
- 保留"添加一行"按钮用于增加输入框，保留每行的删除按钮（至少保留 1 行）。
- 按用户明确要求，批量添加**保持仅填名称**（每行一个名称输入框），不添加图标/父级/排序字段。此点与 Web 端（批量每行含四字段）有意不同，以用户的简化要求为准。

### 涉及文件

- `presentation/categories/CategoryScreen.kt`（单个添加表单、按钮标签、批量添加初始行数）
- `presentation/categories/CategoryViewModel.kt`（`createCategory` 透传 icon/parentId/sortOrder）
- `data/remote/dto/CategoryDtos.kt`（`CreateCategoryRequest` 增加 `sort_order`）
- `data/repository/CategoryRepositoryImpl.kt`（如 `createCategory` 签名需扩展以携带新字段）

### 边界情况

- 父级选择器仅列出与当前 tab 同类型的分类（服务端强制子分类 type 与父级一致）。
- 选择二级分类作为父级时，新分类为三级（最大深度）；服务端会校验，若超限返回错误，前端展示。
- `sort_order` 留空时不传（或传 0），由服务端按默认值处理。

---

## 第五部分：账单 · 长按删除 + 批量删除（新增 四.2）

### 现状与根因

- 账单列表项 `BillListItem` 仅有 `.clickable`（点击进详情），无长按、无多选（`BillListScreen.kt:360-377`）。
- `BillListViewModel` 有单条 `deleteBill()`（成功后本地 `filter` 移除），但从未被 UI 调用；无批量删除方法。
- 服务端无批量删除接口（bill 模块仅有单条 `DELETE /:id` 与清空回收站）。

### 设计

**服务端新增批量删除接口**

- 路由：`DELETE /api/v1/ledgers/:ledgerId/bills/batch`
- 请求体：`{ "ids": [1, 2, 3] }`
- 行为：对指定账单逐条执行软删除（与单条删除一致，进回收站），校验账本成员权限及账单归属该账本；记录操作日志。
- 注册位置：在 `/:id` 通配符路由**之前**注册（沿用现有 `/trash` 路由的模式，`handler.go:34-40`）。Gin v1.12 支持静态路由与通配符共存（现有 `DELETE /trash` 与 `DELETE /:id` 并存即为例证）。
- 入参校验：`ids` 非空；去重；对不属于该账本或不存在的 ID 的处理策略（跳过并继续，或整体报错）以实现计划为准，默认"跳过非法 ID、删除合法 ID"。

**Android 端数据层**

- `BillApi` 增加 `batchDeleteBills(ledgerId, request: BatchDeleteRequest)`，`BatchDeleteRequest(val ids: List<Long>)`。
- `BillRepository` / `BillRepositoryImpl` 增加 `batchDeleteBills(ledgerId, ids): Result<Unit>`。
- `BillListViewModel` 增加批量删除方法与多选状态。

**Android 端 UI（BillListScreen）**

- **进入多选**：长按任一账单条目进入多选模式。
- **多选模式**：
  - 每个条目显示勾选框（Checkbox），点击条目切换选中状态。
  - 顶部工具条切换为选择工具条：显示"已选 N 项"、全选/取消全选按钮、删除按钮、取消（退出多选）按钮。
- **批量删除**：点删除按钮弹出确认框（"确定删除选中的 N 笔账单？删除后可在回收站恢复"），确认后调用批量删除接口；成功后退出多选模式并刷新列表（本地 `filter` 移除已删条目 + 后续 ON_RESUME/下拉刷新兜底）。
- 多选状态用 `remember { mutableStateOf(setOf<Long>()) }` 或 ViewModel 中的 `selectedIds: StateFlow<Set<Long>>` 管理（以实现计划为准）。

### 涉及文件

- 服务端：`server/internal/bill/handler.go`（路由 + handler）、`service.go`（批量删除逻辑）、`repository.go`（如需批量软删方法）
- Android：`data/remote/api/BillApi.kt`、`data/remote/dto/BillDtos.kt`（`BatchDeleteRequest`）、`data/repository/BillRepositoryImpl.kt`、`domain/repository/BillRepository.kt`、`presentation/bills/BillListScreen.kt`、`presentation/bills/BillListViewModel.kt`

### 边界情况

- 长按与点击进详情不冲突：长按进多选，单击进详情（多选模式下单击为切换选中）。
- 批量删除失败：展示错误提示，保留多选状态以便重试。
- 删除后列表刷新与第一部分地基方案一致。

---

## 验证与测试

- **地基**：新建账单→返回列表立即可见；编辑账单备注→返回详情/列表立即显示新值；删除账单→返回列表立即消失；删除失败有提示。
- **分类选择器**：父分类可选中；无子级一级分类可选中；二/三级可展开可选中；收支类型过滤正确。
- **统计**：切日/周/月仅趋势图加载、其余图表不闪；切到空三级显示"暂无数据"且层级按钮仍在、可切回。
- **分类管理**：单个添加可填名称/图标/父级/排序并生效；两按钮文字可辨；批量添加默认 1 框。
- **批量删除**：长按进多选、勾选、批量删除后账单进回收站、列表刷新。
- 编译验证命令：`cd Android && JAVA_HOME="C:/Program Files/Android/Android Studio/jbr" ./gradlew :app:compileDebugKotlin --quiet`；服务端：`cd server && go build ./...`。

## 实现顺序建议

1. 第一部分（地基·返回刷新）——为后续删除/编辑相关改动提供刷新保障。
2. 第二部分（分类选择器）。
3. 第三部分（统计）。
4. 第四部分（分类管理）。
5. 第五部分（批量删除，含服务端改动）。
