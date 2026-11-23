# 支行竞标系统（bankBidding）

劳动竞赛支行竞标系统：总行下达分配目标，支行按轮次加投竞标，实时统计与激励费用核算。

## 目录结构

```
企微支行竞拍/
├── bankBidding/          前端（Vue 3 + Vite 5 + Pinia）
│   ├── src/              页面、组件、接口封装、设计令牌
│   ├── dist/             构建产物（npm run build 生成，未入库）
│   └── vite.config.ts    base=/bankBidding/，/bankBidding/api 代理到 8091
├── borf-bankBidding/     后端（Spring Boot 3.5 / JDK 17 / MyBatis-Plus / Flyway）
│   ├── src/main/java/com/bankBidding/
│   ├── src/main/resources/application.yml        通用配置
│   ├── src/main/resources/application-prod.yml   数据库、Nacos、JWT 等部署配置
│   └── target/borf-bankBidding.jar               打包产物（未入库）
├── tools/
│   └── preview-server.cjs   本地静态服务器 + /bankBidding/api 反代（无 nginx 时用）
└── .gitignore
```

## 运行

后端（端口 8091，context-path `/bankBidding`）：

```bash
cd borf-bankBidding
mvn clean package -DskipTests
java -jar target/borf-bankBidding.jar --spring.profiles.active=prod
```

前端：

```bash
cd bankBidding
pnpm install
pnpm build            # 产出 dist/
node ../tools/preview-server.cjs --port 80 --api 8091   # 或交给 nginx
```

访问：`http://127.0.0.1/bankBidding/`（根路径 302 跳转）

## 部署要点

| 项 | 值 |
| --- | --- |
| 前端前缀 | `/bankBidding/` |
| 后端端口 / 前缀 | `8091` / `/bankBidding` |
| 服务名（Nacos） | `borf-bankBidding` |
| 数据库 | MySQL 8，库 `labor_bid`，Flyway 自动建表 |
| 配置 | 数据库、Redis、JWT、Nacos 账号都在 `application-prod.yml`，可用环境变量覆盖 |

nginx 需把 `/bankBidding/` 指向 `dist`（SPA 回退 index.html），`/bankBidding/api/` 反代到 `127.0.0.1:8091`，`/` 302 到 `/bankBidding/`。

## 账号

管理员 `admin / Borf@2026`；支行用工号登录，初始口令 `Borf@2026`。