# 异构数据采集任务管理系统

毕业设计项目的当前整合版本，围绕“异构数据采集任务管理”展开，包含从命令行原型到 Spring Boot 服务的渐进式实现，以及开题、计划和周记文档。

## 当前进展

- `prototype/` 提供单机 CSV 采集原型，支持配置任务、手动执行、字段校验和按运行编号保存日志与结果。
- `task-manager/` 提供 Spring Boot 任务管理服务，支持 CSV 与 HTTP JSON 数据源、任务创建、手动执行、运行历史、日志查询和 JSON Lines 结果写入。
- 任务管理服务使用 MySQL 持久化数据源、任务、运行记录和日志，`demo` 配置提供 HTTP 成功与异常演示接口。
- 根目录保留毕业设计开题报告、工作计划和周记等阶段性文档，便于追踪项目演进。

## 目录说明

| 目录 | 内容 |
| --- | --- |
| `prototype/` | JDK 17 可直接运行的 CSV 采集原型和演示数据 |
| `task-manager/` | Spring Boot、MyBatis-Plus、MySQL 任务管理服务 |
| 根目录文档 | 开题报告、工作计划和阶段周记 |

## 快速开始

### CSV 原型

需要 JDK 17 或更高版本。

```powershell
cd .\prototype
java CsvCollector.java --source '.\data\orders.csv'
```

### 任务管理服务

需要 JDK 17、Maven 3.9 和 MySQL 8.4 LTS。详细启动步骤、接口说明和演示用例见 [`task-manager/README.md`](task-manager/README.md)。

```powershell
cd .\task-manager
powershell -ExecutionPolicy Bypass -File .\scripts\start.ps1 -SkipBuild -Background
powershell -ExecutionPolicy Bypass -File .\scripts\demo.ps1
```

## 当前限制与后续计划

当前手动触发采用同步执行，HTTP 适配器支持无认证 GET 请求和 JSON 对象数组。后续计划接入 Quartz 定时调度，并扩展数据库型数据源。
