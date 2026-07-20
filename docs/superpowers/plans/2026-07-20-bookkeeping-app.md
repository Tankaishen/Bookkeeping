# 记账软件 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build a full-stack personal bookkeeping application with multi-level categories, soft delete/restore, chart statistics, and multi-method authentication.

**Architecture:** Go backend (Gin + GORM + MySQL) with classic layered architecture (handler → service → repository), organized by feature modules. React frontend (TypeScript + Vite + Ant Design + ECharts) with page-based routing.

**Tech Stack:** Go 1.21+, Gin, GORM, MySQL 8.0+, golang-jwt, bcrypt, robfig/cron, React 18, TypeScript, Vite, Ant Design 5, ECharts 5, Zustand, Axios, React Router v6

## Global Constraints

- Go 1.21+, MySQL 8.0+, Node.js 18+
- All API responses: `{"code": 0, "message": "success", "data": {...}}`
- JWT access_token 2h, refresh_token 7d; passwords bcrypt-hashed
- Soft-deleted bills auto-purged after 30 days via cron
- Statistics aggregate by original currency (no auto-conversion v1)
- bills.source defaults "manual" (AI extension point)
- Max 3-level category hierarchy; optimistic locking via version field
- Amounts: decimal(12,2)

---

## Phase 1: Backend Foundation

### Task 1: Project Scaffolding + Database + Models

**Files:**
- Create: `server/go.mod`, `server/cmd/server/main.go`
- Create: `server/config/config.go`, `server/config/config.yaml`
- Create: `server/internal/common/database.go`, `server/internal/common/response.go`, `server/internal/common/errors.go`
- Create: `server/internal/models/models.go`

**Interfaces:**
- Produces: `common.InitDB(cfg)`, `common.Success(c, data)`, `common.Error(c, httpCode, code, msg)`, `config.Load(path)`, `models.AutoMigrate(db)`

- [ ] **Step 1:** `cd server && go mod init bookkeeping`
- [ ] **Step 2:** Install deps: `go get github.com/gin-gonic/gin gorm.io/gorm gorm.io/driver/mysql gopkg.in/yaml.v3 github.com/golang-jwt/jwt/v5 golang.org/x/crypto github.com/robfig/cron/v3`
- [ ] **Step 3:** Create `config/config.go` — Config struct with Server, Database, JWT, OAuth, Storage sub-structs; `Load(path)` reads YAML with defaults (port 8080, access_expiry 2h, refresh_expiry 7d, storage local ./uploads, max_size 10MB)
- [ ] **Step 4:** Create `config/config.yaml` — MySQL localhost:3306/bookkeeping, JWT secret placeholder, OAuth github/wechat placeholders, storage local
- [ ] **Step 5:** Create `internal/common/database.go` — `InitDB(cfg)` opens MySQL via GORM with DSN, debug mode logs SQL
- [ ] **Step 6:** Create `internal/common/response.go` — `Response{Code,Message,Data}`, `Success()`, `Error()`, convenience helpers (ErrorBadRequest, ErrorUnauthorized, ErrorForbidden, ErrorNotFound, ErrorConflict, ErrorInternal)
- [ ] **Step 7:** Create `internal/common/errors.go` — sentinel errors: ErrUserNotFound, ErrUserExists, ErrInvalidCredential, ErrTokenExpired, ErrTokenInvalid, ErrLedgerNotFound, ErrNotLedgerMember, ErrNotLedgerAdmin, ErrNotLedgerOwner, ErrCategoryNotFound, ErrCategoryHasChild, ErrCategoryHasBill, ErrCategoryMaxLevel, ErrBillNotFound, ErrBillVersionConflict, ErrBillNotDeleted, ErrFileTooLarge, ErrInvalidFileType
- [ ] **Step 8:** Create `internal/models/models.go` — All GORM models per spec: User, UserOAuth, Ledger, LedgerMember, Category (with Children []Category gorm:"-"), Bill (with gorm.DeletedAt, Category/Attachments/Transfer preloads), BillAttachment, Transfer, OperationLog. `AutoMigrate(db)` migrates all. Indexes per spec.
- [ ] **Step 9:** Create `cmd/server/main.go` — Load config, InitDB, AutoMigrate, gin.Default(), CORS, GET /health, listen on cfg.Server.Port
- [ ] **Step 10:** `go build ./...` — verify compiles
- [ ] **Step 11:** `git init && git add . && git commit -m "feat: project scaffolding with config, database, models"`

---

### Task 2: JWT Utilities + Auth Middleware

**Files:**
- Create: `server/pkg/jwt/jwt.go`, `server/pkg/jwt/jwt_test.go`
- Create: `server/internal/common/middleware.go`

**Interfaces:**
- Produces: `jwt.GenerateTokenPair(userID, username, cfg) (access, refresh, error)`, `jwt.ParseToken(tokenString, secret) (*Claims, error)`, `common.AuthMiddleware(secret)`, `common.CORSMiddleware()`, `common.GetUserID(c)`, `common.GetUsername(c)`

- [ ] **Step 1:** Write `pkg/jwt/jwt_test.go` — tests: generate+parse roundtrip (check UserID, Username, TokenType), expired token error, wrong secret error, refresh token type, expiry duration ~2h
- [ ] **Step 2:** `go test ./pkg/jwt/ -v` — verify FAIL (no impl)
- [ ] **Step 3:** Implement `pkg/jwt/jwt.go` — Claims struct (UserID, Username, TokenType + RegisteredClaims), GenerateTokenPair creates access (HS256, expiry hours) + refresh (expiry days), ParseToken validates and returns Claims
- [ ] **Step 4:** `go test ./pkg/jwt/ -v` — verify PASS
- [ ] **Step 5:** Create `internal/common/middleware.go` — AuthMiddleware extracts Bearer token, parses, checks TokenType=="access", sets user_id/username in context. CORSMiddleware sets Allow-Origin/Methods/Headers. GetUserID/GetUsername helpers.
- [ ] **Step 6:** `go build ./...` — verify
- [ ] **Step 7:** Commit: `git add . && git commit -m "feat: JWT utilities with tests and auth/CORS middleware"`

---

### Task 3: Auth Module (Register, Login, Refresh, Me)

**Files:**
- Create: `server/internal/auth/repository.go`, `server/internal/auth/service.go`, `server/internal/auth/handler.go`, `server/internal/auth/service_test.go`

**Interfaces:**
- Consumes: models, jwt pkg, common middleware
- Produces: `auth.RegisterRoutes(r, h, authMW)` — POST /register, /login, /refresh; GET /me; PUT /me (protected)

- [ ] **Step 1:** Write `service_test.go` — test hashPassword/verifyPassword roundtrip, validateRegisterInput (valid, short username, short password, invalid email, empty username)
- [ ] **Step 2:** `go test ./internal/auth/ -v` — FAIL
- [ ] **Step 3:** Implement `repository.go` — CRUD for User, UserOAuth, Ledger, LedgerMember, Category (for default ledger creation)
- [ ] **Step 4:** Implement `service.go` — Register (validate, check existing, bcrypt hash, create user, createDefaultLedger with default categories, return tokens), Login (find by username, verify password, check status, return tokens), RefreshToken (parse refresh token, find user, new tokens), GetProfile, UpdateProfile. `buildDefaultCategories(ledgerID)` creates expense categories (餐饮/交通/购物/居住/娱乐/医疗/教育/其他 with children) and income categories (工资/奖金/兼职/投资/红包/报销/其他) per spec.
- [ ] **Step 5:** Implement `handler.go` — Register, Login, Refresh, GetMe, UpdateMe handlers + RegisterRoutes
- [ ] **Step 6:** `go test ./internal/auth/ -v` — PASS
- [ ] **Step 7:** Wire into main.go: create authRepo, authSvc, authHandler, authMiddleware, register routes at /api/v1/auth
- [ ] **Step 8:** `go build ./...` + manual curl test register/login
- [ ] **Step 9:** Commit: `git commit -m "feat: auth module with register, login, refresh, profile"`

---

### Task 4: OAuth Module (GitHub + WeChat)

**Files:**
- Create: `server/internal/auth/oauth.go`
- Modify: `server/internal/auth/service.go` (add HandleOAuthCallback, fetchGitHubUser, fetchWeChatUser)
- Modify: `server/internal/auth/handler.go` (add OAuthRedirect, OAuthCallback, register routes)

- [ ] **Step 1:** Add to service.go: `HandleOAuthCallback(provider, code)` — exchange code for token, fetch user info, find-or-create local user + OAuth binding, create default ledger for new users, return TokenResponse
- [ ] **Step 2:** Create `oauth.go` — OAuthRedirect builds GitHub/WeChat authorize URL and 302 redirects; OAuthCallback reads code param, calls HandleOAuthCallback
- [ ] **Step 3:** Update RegisterRoutes: add GET /oauth/:provider and GET /oauth/:provider/callback
- [ ] **Step 4:** `go build ./...` — verify
- [ ] **Step 5:** Commit: `git commit -m "feat: OAuth redirect and callback for GitHub and WeChat"`

---

## Phase 2: Backend Feature Modules

### Task 5: Ledger Module (CRUD + Members)

**Files:**
- Create: `server/internal/ledger/repository.go`, `server/internal/ledger/service.go`, `server/internal/ledger/handler.go`, `server/internal/ledger/service_test.go`

**Interfaces:**
- Produces: `ledger.RegisterRoutes(r, h, authMW)` — GET/POST /ledgers, GET/PUT/DELETE /ledgers/:id, GET/POST/DELETE /ledgers/:id/members

- [ ] **Step 1:** Write `service_test.go` — test validateLedgerName (valid, empty, too long)
- [ ] **Step 2:** `go test ./internal/ledger/ -v` — FAIL
- [ ] **Step 3:** Implement `repository.go` — Create, FindByID, Update, Delete, FindByUserID (JOIN ledger_members), CreateMember, FindMember, FindMembers, DeleteMember, DeleteMembers
- [ ] **Step 4:** Implement `service.go` — Create (validate name, create ledger + admin member), List, Get (check membership), Update (check admin), Delete (check owner, delete members first), ListMembers, AddMember (check admin, check not existing), RemoveMember (check admin, cannot remove owner). checkMembership/checkAdmin helpers.
- [ ] **Step 5:** Implement `handler.go` — all handlers + RegisterRoutes
- [ ] **Step 6:** `go test ./internal/ledger/ -v && go build ./...` — PASS
- [ ] **Step 7:** Wire into main.go at /api/v1/ledgers
- [ ] **Step 8:** Commit: `git commit -m "feat: ledger module with CRUD and member management"`

---

### Task 6: Category Module (Tree CRUD)

**Files:**
- Create: `server/internal/category/repository.go`, `server/internal/category/service.go`, `server/internal/category/handler.go`, `server/internal/category/service_test.go`

**Interfaces:**
- Produces: `category.RegisterRoutes(r, h, authMW)` at /ledgers/:ledgerId/categories — GET (tree), POST, PUT /:id, DELETE /:id

- [ ] **Step 1:** Write `service_test.go` — test buildTree (5 categories → 2 top-level, nested children), validateCategoryLevel (parent level 0/1/2 ok, 3 error)
- [ ] **Step 2:** `go test ./internal/category/ -v` — FAIL
- [ ] **Step 3:** Implement `repository.go` — Create, FindByID, Update, Delete, FindByLedgerID (with type filter, ordered), HasChildren, HasBills
- [ ] **Step 4:** Implement `service.go` — GetTree (fetch flat list, buildTree into nested), Create (validate type/name, check parent exists + same ledger + level ≤ 3), Update (name/icon/sort_order), Delete (check no children, check no bills)
- [ ] **Step 5:** Implement `handler.go` — GetTree (?type= filter), Create, Update, Delete + RegisterRoutes
- [ ] **Step 6:** `go test ./internal/category/ -v && go build ./...` — PASS
- [ ] **Step 7:** Wire into main.go at /api/v1/ledgers/:ledgerId/categories
- [ ] **Step 8:** Commit: `git commit -m "feat: category module with tree CRUD and level validation"`

---

### Task 7: Bill Module (CRUD + Soft Delete + Restore + Trash)

**Files:**
- Create: `server/internal/bill/repository.go`, `server/internal/bill/service.go`, `server/internal/bill/handler.go`, `server/internal/bill/service_test.go`

**Interfaces:**
- Produces: `bill.RegisterRoutes(r, h, authMW)` at /ledgers/:ledgerId/bills — GET (list+filter), POST, GET /:id, PUT /:id (optimistic lock), DELETE /:id (soft), POST /:id/restore, GET /trash, DELETE /trash

- [ ] **Step 1:** Write `service_test.go` — test validateBillType (income/expense/transfer ok, invalid/empty error), validateAmount (positive ok, 0/negative/too large error), validateCurrency (CNY/USD ok, empty/toolong error)
- [ ] **Step 2:** `go test ./internal/bill/ -v` — FAIL
- [ ] **Step 3:** Implement `repository.go` — Create, FindByID (Preload Category/Attachments/Transfer), Update, UpdateWithVersion (WHERE version=expected, increment), SoftDelete (GORM DeletedAt), Restore (Unscoped update deleted_at=nil), PermanentDelete (Unscoped), List (filter by type/category/date range/keyword/currency, paginate, Preload Category), ListTrash (Unscoped, deleted_at IS NOT NULL), EmptyTrash, FindExpiredBills(before time), FindDeletedByID, CreateTransfer, UpdateTransfer, DeleteTransfer, CreateAttachment, DeleteAttachment, FindAttachment, DeleteAttachmentsByBillID, CreateLog
- [ ] **Step 4:** Implement `service.go` — Create (validate, create bill, create transfer if type=transfer, log operation), Get, Update (validate, UpdateWithVersion → 409 on conflict, log), List (paginate), SoftDelete (log), Restore (find deleted, restore, log), ListTrash, EmptyTrash (log). logOperation writes to operation_logs.
- [ ] **Step 5:** Implement `handler.go` — List (bind query params), Create, Get, Update (409 on version conflict), Delete, Restore, ListTrash, EmptyTrash + RegisterRoutes (note: /trash routes before /:id to avoid conflict)
- [ ] **Step 6:** `go test ./internal/bill/ -v && go build ./...` — PASS
- [ ] **Step 7:** Wire into main.go at /api/v1/ledgers/:ledgerId/bills
- [ ] **Step 8:** Commit: `git commit -m "feat: bill module with CRUD, soft delete, restore, trash"`

---

### Task 8: Bill Attachments + File Storage

**Files:**
- Create: `server/pkg/storage/storage.go`
- Create: `server/internal/bill/attachment.go`

- [ ] **Step 1:** Implement `pkg/storage/storage.go` — Storage struct with cfg; New() creates local dir; Save(file, filename) generates nano-timestamp name, copies to local_path, returns /uploads/name URL; Delete(url) removes file; ValidateFile checks size ≤ maxMB and extension in (.jpg/.jpeg/.png/.gif/.webp)
- [ ] **Step 2:** Implement `internal/bill/attachment.go` — AttachmentHandler with repo+storage+maxSize; Upload handler (verify bill exists, FormFile, validate, save, create BillAttachment record); Delete handler (find attachment, delete file + record); RegisterAttachmentRoutes (POST /:id/attachments, DELETE /:id/attachments/:attachId)
- [ ] **Step 3:** Wire into main.go: create storage.New(cfg.Storage), billAttHandler, register attachment routes, r.Static("/uploads", cfg.Storage.LocalPath)
- [ ] **Step 4:** `go build ./...` — verify
- [ ] **Step 5:** Commit: `git commit -m "feat: file storage and bill attachment upload/delete"`

---

### Task 9: Statistics Module

**Files:**
- Create: `server/internal/statistics/service.go`, `server/internal/statistics/handler.go`

- [ ] **Step 1:** Implement `service.go` — Service with *gorm.DB; baseQuery(ledgerID, StatQuery) builds filtered query (date range, type, currency, deleted_at IS NULL); Summary (SUM income/expense, balance); ByCategory (GROUP BY category_id JOIN categories, calculate percentages); Trend (DATE_FORMAT by day/week/month granularity, SUM CASE income/expense); Compare (monthly income vs expense); Top (GROUP BY category ORDER BY total DESC LIMIT n)
- [ ] **Step 2:** Implement `handler.go` — Summary, ByCategory, Trend, Compare, Top handlers + RegisterRoutes at /ledgers/:ledgerId/statistics
- [ ] **Step 3:** Wire into main.go
- [ ] **Step 4:** `go build ./...` — verify
- [ ] **Step 5:** Commit: `git commit -m "feat: statistics module with summary, category, trend, compare, top"`

---

### Task 10: Cron Job (30-Day Cleanup)

**Files:**
- Create: `server/pkg/cron/cleanup.go`

- [ ] **Step 1:** Implement `cleanup.go` — StartCleanupJob(db, storage) creates robfig/cron, AddFunc "0 2 * * *" (daily 2AM), cleanupExpiredBills finds bills with deleted_at < now-30days (Unscoped), for each: delete attachment files from storage, delete attachment records, delete transfer record, permanently delete bill (Unscoped)
- [ ] **Step 2:** Wire into main.go: `cron.StartCleanupJob(db, st)` after routes
- [ ] **Step 3:** `go build ./...` — verify
- [ ] **Step 4:** Commit: `git commit -m "feat: daily cron to purge bills deleted over 30 days"`

---

## Phase 3: Frontend Foundation

### Task 11: React Scaffolding + Core Infrastructure

**Files:**
- Create: `web/` via `npm create vite@latest web -- --template react-ts`
- Create: `web/src/types/index.ts`, `web/src/api/client.ts`, `web/src/stores/auth.ts`, `web/src/stores/ledger.ts`
- Create: `web/src/App.tsx`

- [ ] **Step 1:** `npm create vite@latest web -- --template react-ts && cd web && npm install`
- [ ] **Step 2:** `npm install antd @ant-design/icons echarts echarts-for-react zustand axios react-router-dom dayjs`
- [ ] **Step 3:** Create `src/types/index.ts` — all TypeScript interfaces: User, TokenResponse, Ledger, LedgerMember, Category, Bill, BillAttachment, Transfer, BillListResponse, SummaryResponse, CategoryStat, TrendPoint, ComparePoint, TopItem, ApiResponse<T>
- [ ] **Step 4:** Create `src/api/client.ts` — Axios instance baseURL /api/v1, request interceptor adds Bearer token from localStorage, response interceptor handles 401 → try refresh token → redirect /login on failure
- [ ] **Step 5:** Create `src/stores/auth.ts` — Zustand store: user, isAuthenticated, login(username,password), register(username,email,password), logout(), fetchProfile()
- [ ] **Step 6:** Create `src/stores/ledger.ts` — Zustand store: ledgers[], currentLedger, fetchLedgers(), setCurrentLedger()
- [ ] **Step 7:** Create `src/App.tsx` — BrowserRouter with routes: /login → Login, / → PrivateRoute(MainLayout) with children: /bills, /bills/new, /bills/:id/edit, /trash, /statistics, /categories, /ledgers, /settings. PrivateRoute checks isAuthenticated, redirects to /login.
- [ ] **Step 8:** `npm run build` — verify (pages are stubs)
- [ ] **Step 9:** Commit: `git commit -m "feat: React scaffolding with routing, API client, stores, types"`

---

### Task 12: Main Layout + Login Page

**Files:**
- Create: `web/src/components/MainLayout.tsx`
- Create: `web/src/pages/Login/index.tsx`

- [ ] **Step 1:** Create `MainLayout.tsx` — Ant Design Layout with Sider (Menu: 账单/统计/分类/账本/回收站/设置, icons), Header (ledger selector dropdown, user avatar + dropdown with logout), Content (Outlet). On mount: fetchProfile, fetchLedgers. Ledger selector uses useLedgerStore.
- [ ] **Step 2:** Create `pages/Login/index.tsx` — Ant Design Card centered, Tabs for 登录/注册. Login form: username + password + submit + GitHub/WeChat buttons (link to /api/v1/auth/oauth/github). Register form: username + email + password + confirm. On success: navigate to /bills. Error: message.error.
- [ ] **Step 3:** Create stub pages for Bills, Trash, Statistics, Categories, Ledgers, Settings (simple div with page name) so routing works
- [ ] **Step 4:** `npm run build` — verify
- [ ] **Step 5:** Commit: `git commit -m "feat: main layout with sidebar navigation and login/register page"`

---

## Phase 4: Frontend Feature Pages

### Task 13: Bill List + Create/Edit Form

**Files:**
- Create: `web/src/api/bill.ts`, `web/src/api/category.ts`
- Create: `web/src/pages/Bills/index.tsx`, `web/src/pages/Bills/BillForm.tsx`

- [ ] **Step 1:** Create `src/api/bill.ts` — listBills(ledgerId, params), createBill(ledgerId, data), getBill(ledgerId, id), updateBill(ledgerId, id, data), deleteBill(ledgerId, id), restoreBill(ledgerId, id), listTrash(ledgerId, params), emptyTrash(ledgerId), uploadAttachment(ledgerId, billId, file), deleteAttachment(ledgerId, billId, attachId)
- [ ] **Step 2:** Create `src/api/category.ts` — getCategoryTree(ledgerId, type), createCategory, updateCategory, deleteCategory
- [ ] **Step 3:** Create `pages/Bills/index.tsx` — Filter bar (type select, date range picker, category cascader, keyword search). Ant Design Table with columns: date, type tag (income green/expense red/transfer blue), category, amount, note, actions (edit/delete). Pagination. Delete → confirm modal → soft delete. "新建账单" button → /bills/new.
- [ ] **Step 4:** Create `pages/Bills/BillForm.tsx` — Form: type radio (income/expense/transfer), amount InputNumber, currency Select (CNY/USD/EUR/GBP/JPY), category Cascader (from getCategoryTree, 3-level), date DatePicker, note TextArea, transfer fields (from_account, to_account, exchange_rate) shown when type=transfer, attachment Upload (drag, image preview). Edit mode: load bill by id, populate form, include version for optimistic lock. Submit → create or update → navigate back.
- [ ] **Step 5:** `npm run build` — verify
- [ ] **Step 6:** Commit: `git commit -m "feat: bill list with filters and create/edit form"`

---

### Task 14: Trash Page

**Files:**
- Create: `web/src/pages/Trash/index.tsx`

- [ ] **Step 1:** Create `pages/Trash/index.tsx` — Table of soft-deleted bills (from listTrash API). Columns: date, type, category, amount, deleted_at, actions (恢复/彻底删除). Restore button calls restoreBill. "清空回收站" button with danger confirm → emptyTrash. Pagination.
- [ ] **Step 2:** `npm run build` — verify
- [ ] **Step 3:** Commit: `git commit -m "feat: trash page with restore and permanent delete"`

---

### Task 15: Statistics Dashboard (Charts)

**Files:**
- Create: `web/src/api/statistics.ts`
- Create: `web/src/pages/Statistics/index.tsx`
- Create: `web/src/pages/Statistics/components/SummaryCards.tsx`
- Create: `web/src/pages/Statistics/components/CategoryPie.tsx`
- Create: `web/src/pages/Statistics/components/TrendLine.tsx`
- Create: `web/src/pages/Statistics/components/CompareBar.tsx`
- Create: `web/src/pages/Statistics/components/TopRank.tsx`

- [ ] **Step 1:** Create `src/api/statistics.ts` — getSummary, getByCategory, getTrend, getCompare, getTop (all with ledgerId + query params)
- [ ] **Step 2:** Create `SummaryCards.tsx` — 4 Ant Design Statistic cards: 本月收入, 本月支出, 本月结余, with color coding (green/red)
- [ ] **Step 3:** Create `CategoryPie.tsx` — ECharts pie/doughnut chart from by-category data. Props: data CategoryStat[]. Show category name + percentage in tooltip. Click to filter (optional drill-down).
- [ ] **Step 4:** Create `TrendLine.tsx` — ECharts line chart from trend data. Two lines: income (green) + expense (red). X-axis: period. Granularity switcher (day/week/month buttons).
- [ ] **Step 5:** Create `CompareBar.tsx` — ECharts grouped bar chart from compare data. Two bars per month: income vs expense.
- [ ] **Step 6:** Create `TopRank.tsx` — ECharts horizontal bar chart from top data. Top 10 categories by amount.
- [ ] **Step 7:** Create `pages/Statistics/index.tsx` — Date range picker at top. Grid layout: SummaryCards (full width row), CategoryPie + TrendLine (2-col row), CompareBar + TopRank (2-col row). All charts receive ledgerId + date range, refetch on change.
- [ ] **Step 8:** `npm run build` — verify
- [ ] **Step 9:** Commit: `git commit -m "feat: statistics dashboard with pie, line, bar, and rank charts"`

---

### Task 16: Category Management Page

**Files:**
- Create: `web/src/pages/Categories/index.tsx`

- [ ] **Step 1:** Create `pages/Categories/index.tsx` — Tabs: 支出分类 / 收入分类. Ant Design Tree component showing 3-level hierarchy. Add button (modal: name, icon, parent select). Edit (inline or modal). Delete (confirm, API rejects if has children/bills). Drag to reorder (update sort_order). Uses getCategoryTree, createCategory, updateCategory, deleteCategory APIs.
- [ ] **Step 2:** `npm run build` — verify
- [ ] **Step 3:** Commit: `git commit -m "feat: category management with tree view and CRUD"`

---

### Task 17: Ledger Management Page

**Files:**
- Create: `web/src/api/ledger.ts`
- Create: `web/src/pages/Ledgers/index.tsx`

- [ ] **Step 1:** Create `src/api/ledger.ts` — listLedgers, createLedger, getLedger, updateLedger, deleteLedger, listMembers, addMember, removeMember
- [ ] **Step 2:** Create `pages/Ledgers/index.tsx` — List of user's ledgers (Card grid). Create button (modal: name, type personal/shared). For shared ledgers: member list, invite (by user ID), remove member. Delete ledger (owner only, danger confirm). Switch current ledger (updates useLedgerStore).
- [ ] **Step 3:** `npm run build` — verify
- [ ] **Step 4:** Commit: `git commit -m "feat: ledger management with member invitation"`

---

### Task 18: Settings Page

**Files:**
- Create: `web/src/pages/Settings/index.tsx`

- [ ] **Step 1:** Create `pages/Settings/index.tsx` — Profile section: avatar upload, username display, email display. Password section: change password form (old + new + confirm). OAuth section: GitHub/WeChat bind/unbind buttons (link to OAuth endpoints). Uses auth store + /auth/me API.
- [ ] **Step 2:** `npm run build` — verify
- [ ] **Step 3:** Commit: `git commit -m "feat: settings page with profile, password, and OAuth binding"`

---

## Phase 5: Integration + Polish

### Task 19: Vite Proxy + Backend Static Serving

**Files:**
- Modify: `web/vite.config.ts`
- Modify: `server/cmd/server/main.go`

- [ ] **Step 1:** Update `vite.config.ts` — add server.proxy: '/api' → 'http://localhost:8080', '/uploads' → 'http://localhost:8080'
- [ ] **Step 2:** Update main.go — in release mode, serve web/dist as static files with NoRoute fallback to index.html (SPA routing)
- [ ] **Step 3:** Test full flow: start backend, start frontend dev server, register → login → create bill → view statistics
- [ ] **Step 4:** Commit: `git commit -m "feat: vite proxy config and backend static file serving"`

---

### Task 20: Final Verification

- [ ] **Step 1:** Run all backend tests: `cd server && go test ./... -v`
- [ ] **Step 2:** Build backend: `go build -o bookkeeping ./cmd/server/`
- [ ] **Step 3:** Build frontend: `cd web && npm run build`
- [ ] **Step 4:** Start backend, verify all API endpoints respond correctly via curl/Postman
- [ ] **Step 5:** Start frontend, verify all pages render and interact correctly
- [ ] **Step 6:** Test full user journey: register → login → create category → create bill → view statistics → soft delete → restore → trash → empty trash
- [ ] **Step 7:** Final commit: `git commit -m "chore: final integration verification"`
