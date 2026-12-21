# Phase 1 演示数据

本目录是独立的课程演示快照，不会被默认 `./data` 配置自动覆盖。包含 7 个账号（1 管理员、2 普通用户、2 商家账号、2 配送员）、2 个配送中心、2 个商家站点和 12 条覆盖全部状态的运单。

演示账号密码均为 `123456`，仅用于本地课程演示：

- `admin`：管理员；
- `customer_a` / `customer_b`：普通用户，运单按用户隔离；
- `merchant_a` / `merchant_b`：分别显式绑定商家 1 / 2；
- `courier_a` / `courier_b`：分别负责不同运单。

项目现有后端仍采用原有 MySQL + JSON hybrid 机制。若用本目录启动，请先准备隔离的课程演示数据库，并在 `backend` 目录执行：

```bash
./mvnw spring-boot:run -Dspring-boot.run.arguments="--storage.data-dir=./data/demo"
```

不要把该命令直接用于保存有正式账号的共享数据库；启动引导可能按既有 hybrid 规则导入或同步用户、站点数据。本阶段真实 HTTP 验证使用的是临时运单目录，未改写正式运单快照。
