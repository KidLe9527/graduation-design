# CSV 采集原型

用一个本地 CSV 数据源演示配置采集任务、手动执行和查看结果的过程。只需要 JDK 17 或更高版本，适合用小文件做演示。

## 配置和运行

从项目根目录进入 `prototype`，直接传入要采集的 CSV 路径。

```powershell
cd .\prototype
java CsvCollector.java --source '.\data\orders.csv'
```

可以输入任意位置的本地 CSV。使用相对路径时，以当前 PowerShell 目录为准。路径含有空格时，用引号包住整个路径。

```powershell
$source = Read-Host '请输入 CSV 文件路径'
java CsvCollector.java --source $source
```

也可以像之前一样运行 `java CsvCollector.java task.properties`。配置文件中的 `task.name` 是任务名，`csv.path` 的相对路径以配置文件所在目录为准。

CSV 第一条记录是字段名。字段名应非空且互不重复，后续每条记录的列数应和表头一致。带逗号、双引号或换行的字段可用双引号包围，字段内的双引号用两个连续的双引号表示。

## 查看结果

从 `prototype` 启动时，运行记录按日期保存到 `prototype/runs/日期/编号/`。当天第一次运行编号为 `1`，之后每次运行递增。日志文件名为 `yyyy-MM-dd_HH-mm-编号.log`，例如 `2026-12-13_19-09-1.log`。文件名使用本机时间，日志正文中的时间戳使用 UTC。

日志记录任务名、实际数据源路径、耗时以及 `SUCCESS` 或 `FAILED` 状态。成功时，`result.csv` 保存通过校验的数据。失败时，日志记录原因。终端会打印相应的日志路径。

正常样例为 `data/orders.csv`，共 3 条数据。用 `data/bad-columns.csv` 演示数据列数不一致，再用 `data/missing.csv` 演示文件不存在。完整顺序见 [组会演示稿](demo-script.md)。

退出码 `0` 表示采集成功，`1` 表示采集失败且已写入日志，`2` 表示启动参数、任务配置或运行日志出现错误。
