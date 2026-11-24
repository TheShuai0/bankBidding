# 支行竞标系统（bankBidding）

劳动竞赛支行竞标系统：总行下达分配目标，支行按轮次加投竞标，实时统计与激励费用核算。

> 本版本为**离线内网部署版**：不依赖 Flyway 自动迁移、不连 Nacos / Redis / 企微接口，除同网段 MySQL 外不需要任何网络。

## 目录结构

```
企微支行竞拍/
├── bankBidding/          前端（Vue 3 + Vite 5 + Pinia）
│   ├── src/              页面、组件、接口封装、设计令牌
│   ├── dist/             构建产物（vite build 生成，未入库）
│   └── vite.config.ts    base=/bankBidding/
├── borf-bankBidding/     后端（Spring Boot 3.5 / JDK 17 / MyBatis-Plus）
│   ├── src/main/java/com/bankBidding/
│   ├── src/main/resources/application.yml        通用配置
│   ├── src/main/resources/application-prod.yml   数据库、JWT 等部署配置
│   ├── db/init/01-schema.sql                     建表脚本（19 张表，手工执行）
│   └── target/borf-bankBidding.jar               打包产物（未入库）
├── tools/
│   └── preview-server.cjs   本地静态服务器 + /bankBidding/api 反代（无 nginx 时用）
├── 数据表DDL/               单表 DDL + 总览说明
├── 数据表数据/              全表数据 INSERT 脚本（可选导入）
└── .gitignore
```

## 部署步骤（离线内网）

1. 准备环境：JDK 17、MySQL 8.0（建议同网段），无需外网。

2. 建库建表：

```bash
mysql -h<主机> -uroot -p -e "CREATE DATABASE labor_bid DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;"
mysql -h<主机> -uroot -p labor_bid < borf-bankBidding/db/init/01-schema.sql
# 需要历史数据/示例数据时再执行：
mysql -h<主机> -uroot -p labor_bid < 数据表数据/all-data.sql
```

3. 配置并启动后端（端口 8091，context-path `/bankBidding`）：

```bash
cd borf-bankBidding
java -jar target/borf-bankBidding.jar --spring.profiles.active=prod
```

数据库连接可用环境变量覆盖，无需改包内配置：

| 变量 | 默认值 |
| --- | --- |
| `DB_HOST` | `127.0.0.1` |
| `DB_PORT` | `3306` |
| `DB_NAME` | `labor_bid` |
| `DB_USERNAME` | `bidapp` |
| `DB_PASSWORD` | `bidapp123` |
| `APP_JWT_SECRET` | 内置占位串（**生产必须改**，>= 32 字节） |

启动时会自检库表：缺表直接报错退出并提示要执行的脚本；自检通过会打印
`库表自检通过：库=labor_bid 表=19张 支行=27 赛事=3`。可用 `--app.schema-check=false` 跳过。

4. 前端：直接把 `bankBidding/dist/` 交给 nginx（或内网静态服务器）。

```bash
cd bankBidding
npm install     # 或 pnpm install（首次需要能装依赖的机器，内网可先打包 node_modules）
npm run build   # 产出 dist/
node ../tools/preview-server.cjs --port 80 --api 8091   # 无 nginx 时临时用
```

访问：`http://<服务器IP>/bankBidding/`（根路径 302 跳转）。

## 部署要点

| 项 | 值 |
| --- | --- |
| 前端前缀 | `/bankBidding/` |
| 后端端口 / 前缀 | `8091` / `/bankBidding` |
| 服务名 | `borf-bankBidding`（仅日志/actuator 展示） |
| 数据库 | MySQL 8，库 `labor_bid`，手工执行 `db/init/01-schema.sql` |
| 外部依赖 | 无（不连 Nacos / Redis / 企微 / 互联网） |

nginx 需把 `/bankBidding/` 指向 `dist`（SPA 回退 index.html），`/bankBidding/api/` 反代到 `127.0.0.1:8091`，`/` 302 到 `/bankBidding/`；示例见根目录 `nginx-bankBidding.conf`。

## 账号

管理员 `admin / Borf@2026`；支行用工号登录，初始口令 `Borf@2026`。