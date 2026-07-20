## 记账软件 - 部署启动指南

### 一、一键部署（Docker Compose，推荐）

只需安装 Docker，一条命令完成全部部署（MySQL + 后端 + 前端）：

```bash
docker compose up -d --build
```

启动后访问 http://localhost:8080 即可使用。

常用操作：

| 操作 | 命令 |
|------|------|
| 启动/重建 | `docker compose up -d --build` |
| 查看日志 | `docker compose logs -f app` |
| 停止全部 | `docker compose down` |
| 停止并清除数据 | `docker compose down -v` |
| 仅重启应用 | `docker compose restart app` |

数据持久化说明：MySQL 数据和上传文件分别存储在 Docker volume（`mysql-data`、`uploads-data`）中，`docker compose down` 不会丢失数据，加 `-v` 才会清除。

生产环境建议通过环境变量设置 JWT Secret：

```yaml
# docker-compose.yml 中 app 服务的 environment 部分
- JWT_SECRET=你的随机字符串
```

---

### 二、本地开发模式

环境要求：Go 1.21+、Node.js 18+、Docker（用于运行 MySQL）

#### 1. 启动数据库

```bash
docker run -d --name bookkeeping-mysql \
  -p 3306:3306 \
  -e MYSQL_ROOT_PASSWORD=root123 \
  -e MYSQL_DATABASE=bookkeeping \
  mysql:8.0 \
  --character-set-server=utf8mb4 \
  --collation-server=utf8mb4_unicode_ci
```

等待几秒后确认就绪：

```bash
docker exec bookkeeping-mysql mysqladmin ping -uroot -proot123
```

看到 `mysqld is alive` 即可。

#### 2. 启动后端

```bash
cd server
go run ./cmd/server/
```

首次启动会自动建表。看到 `Server starting on :8080` 表示成功。

如果连接失败，检查 `server/config/config.yaml` 中的数据库配置：

```yaml
database:
  host: 127.0.0.1    # 不要用 localhost，避免 IPv6 解析问题
  port: 3306
  user: root
  password: "root123"
  dbname: bookkeeping
```

#### 3. 启动前端

```bash
cd web
npm install
npm run dev
```

访问 http://localhost:5173，Vite 会自动将 `/api` 和 `/uploads` 请求代理到后端 8080 端口。

---

### 三、手动生产部署（不用 Docker Compose）

前端构建：

```bash
cd web
npm run build
```

后端以 release 模式启动（修改 `config.yaml` 中 `server.mode: release`），会自动读取 `web/dist` 目录提供前端静态文件，单进程服务前后端。

---

### 四、环境变量支持

后端支持通过环境变量覆盖 `config.yaml` 中的配置（Docker Compose 部署时自动使用）：

| 环境变量 | 对应配置 | 默认值 |
|----------|----------|--------|
| `DB_HOST` | database.host | 127.0.0.1 |
| `DB_PORT` | database.port | 3306 |
| `DB_USER` | database.user | root |
| `DB_PASSWORD` | database.password | root123 |
| `DB_NAME` | database.dbname | bookkeeping |
| `JWT_SECRET` | jwt.secret | change-me-in-production |
| `SERVER_PORT` | server.port | 8080 |

---

### 五、OAuth 配置（可选）

如需启用 GitHub / 微信登录，在 `server/config/config.yaml` 中填入对应的 client_id 和 client_secret：

```yaml
oauth:
  github:
    client_id: "你的 GitHub OAuth App Client ID"
    client_secret: "你的 GitHub OAuth App Client Secret"
    redirect_url: "http://localhost:8080/api/v1/auth/oauth/github/callback"
  wechat:
    client_id: "你的微信开放平台 AppID"
    client_secret: "你的微信开放平台 AppSecret"
    redirect_url: "http://localhost:8080/api/v1/auth/oauth/wechat/callback"
```

---

### 六、JWT Secret

生产环境务必修改 `config.yaml` 中的 `jwt.secret` 为随机字符串，或通过环境变量 `JWT_SECRET` 注入。
