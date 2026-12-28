# 异构数据采集任务管理原型

本阶段实现文件 CSV 和 HTTP JSON 两种数据源。Spring Boot 提供管理接口，MySQL 持久化数据源、任务、运行记录与日志，统一执行器将采集结果保存为 JSON Lines 文件。

## 运行项目（Windows PowerShell）

在 `task-manager` 目录打开 PowerShell。开发环境使用 JDK 17、Maven 3.9、MySQL 8.4 LTS。启动脚本会优先使用用户级 `MAVEN_HOME`，未配置时再从 `%LOCALAPPDATA%\Programs\graduation-design-tools` 自动选择 Maven 目录。`JAVA_HOME` 也需要配置为 JDK 17。

可以先确认工具链配置。

```powershell
java -version
mvn -version
```

如果当前终端没有继承新配置，打开一个新的 PowerShell 窗口后再执行启动命令。

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\start.ps1 -SkipBuild -Background
powershell -ExecutionPolicy Bypass -File .\scripts\demo.ps1
```

第一条命令启动本项目专用的 MySQL（3307 端口）和 Spring Boot（8080 端口）。第二条命令依次创建数据源和任务、触发执行并查询数据库中的结果和日志。首次启动时会初始化数据库，数据存放在 `.local/mysql-data`。本地账号密码由脚本生成并保存在 `.local`，该目录不提交到 Git。服务绑定在本机回环地址。

修改 Java 代码后，去掉 `-SkipBuild` 重新构建。后台运行的服务可用以下命令停止。数据库数据和执行结果会保留以供下次启动查询。

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\stop.ps1 -Database
```

## REST 接口

| 方法 | 路径 | 功能 |
| --- | --- | --- |
| POST | `/api/data-sources` | 注册数据源 |
| GET | `/api/data-sources` | 查看已有数据源 |
| POST | `/api/tasks` | 创建任务 |
| GET | `/api/tasks` | 查看已有任务 |
| POST | `/api/tasks/{id}/runs` | 手动执行任务 |
| GET | `/api/tasks/{id}/runs` | 查询任务的执行历史 |
| GET | `/api/runs/{id}` | 查询单次执行详情 |
| GET | `/api/runs/{id}/logs` | 查询执行日志 |
| GET | `/api/runs/{id}/result` | 读取成功运行的 JSON Lines 结果 |

也可以在 PowerShell 中手动创建一个 CSV 任务。

```powershell
$base = 'http://127.0.0.1:8080'
$source = Invoke-RestMethod -Method Post -Uri "$base/api/data-sources" -ContentType 'application/json' -Body (@{
    name = 'Orders CSV'
    type = 'CSV'
    location = (Resolve-Path .\demo-data\orders.csv).Path
} | ConvertTo-Json)
$task = Invoke-RestMethod -Method Post -Uri "$base/api/tasks" -ContentType 'application/json' -Body (@{
    name = 'Import orders'
    dataSourceId = $source.id
} | ConvertTo-Json)
$run = Invoke-RestMethod -Method Post -Uri "$base/api/tasks/$($task.id)/runs"
$run
Invoke-RestMethod -Uri "$base/api/runs/$($run.id)/logs"
Get-Content -LiteralPath $run.resultPath -Encoding utf8
```

HTTP 数据源使用同样的 API。创建数据源时将 `type` 设置为 `HTTP`，`location` 设置为 `http://127.0.0.1:8080/demo/orders`。`demo` 配置开启了本地模拟接口 `/demo/orders`、`/demo/bad-json` 和 `/demo/unavailable`，便于反复重现成功及异常情形。

## 演示用例

| 数据源 | 测试输入 | 预期运行状态 |
| --- | --- | --- |
| CSV | `demo-data/orders.csv` | `SUCCESS`，3 条记录 |
| CSV | `demo-data/bad-columns.csv` | `FAILED`，`BAD_FORMAT` |
| CSV | 不存在的文件 | `FAILED`，`MISSING_SOURCE` |
| HTTP | `/demo/orders` | `SUCCESS`，3 条记录 |
| HTTP | 本机未监听的端口 | `FAILED`，`HTTP_REQUEST_FAILED` |
| HTTP | `/demo/unavailable`（HTTP 503） | `FAILED`，`HTTP_REQUEST_FAILED` |
| HTTP | `/demo/bad-json` | `FAILED`，`BAD_JSON` |

成功执行后，结果保存在 `results/运行ID/result.jsonl`，每行对应一条记录。MySQL 四张表为 `data_source`、`collection_task`、`task_run` 和 `run_log`。日志与运行 ID 关联，失败时保存英文错误分类和具体原因。执行时间戳使用 UTC。

## 代码结构

| 目录 | 职责 |
| --- | --- |
| `core` | 普通 Java 采集适配器接口、CSV 和 HTTP 实现、统一任务执行器、结果写入 |
| `model`、`mapper` | MySQL 表对应的 Java 数据模型与 MyBatis-Plus 访问接口 |
| `service` | 数据源和任务管理、实际执行、运行状态及日志持久化 |
| `web` | 面向 REST API 的控制器和演示接口 |
| `src/main/resources` | 数据库连接、结果目录等配置和建表 SQL |
| `src/test` | 采集内核及正常、异常场景自动化测试 |

HTTP 适配器当前支持无认证的 GET 请求和 JSON 对象数组，CSV 适配器支持 UTF-8 与标准带引号字段。当前手动触发采用同步执行，适用于本周的小规模验证。后续计划在相同执行入口接入 Quartz 定时调度，并扩展数据库型数据源。
