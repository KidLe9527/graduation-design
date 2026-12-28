# CSV 采集原型组会演示稿

## 开场

> 今天演示三次 CSV 采集。我会在命令里指定要采集的文件，先跑一个正常订单表，再跑一个列数不对的文件，最后跑一个不存在的文件。每次执行都会单独留下日志，当天从 1 开始编号，执行结果记在日志正文里。

打开 PowerShell，进入原型目录并确认 Java 版本。

```powershell
Set-Location -LiteralPath 'C:\Users\KidLe\Documents\ChatGPT\graduation-design\prototype'
$java = 'C:\Users\KidLe\AppData\Local\Temp\codex-grad-csv-openjdk-17\jdk-17.0.21.1+2\bin\java.exe'
& $java -version
```

看到 Java 17 后开始采集。若当前 PowerShell 已能直接运行 Java，可用 `$java = 'java'`。

## 一、正常采集

先给老师看 `data/orders.csv` 的表头和三条订单，再运行。

```powershell
Get-Content -LiteralPath '.\data\orders.csv' -Encoding utf8
& $java CsvCollector.java --source '.\data\orders.csv'
"退出码 $LASTEXITCODE"
```

> 这份订单表有订单编号、客户和金额三列。终端显示采集成功，共三条数据，退出码是 0。我打开这次的结果文件和日志，给大家看保存下来的订单，以及日志里的数据源和采集条数。

按终端给出的 `Run directory` 打开 `result.csv`，按 `Log file` 打开日志。指出日志文件名里的日期、时间和当天编号，以及正文里的 `SUCCESS rows=3`。

## 二、数据列数不对

先给老师看格式错误样例，指出第二条记录缺少金额列。

```powershell
Get-Content -LiteralPath '.\data\bad-columns.csv' -Encoding utf8
& $java CsvCollector.java --source '.\data\bad-columns.csv'
"退出码 $LASTEXITCODE"
```

> 这个文件能找到，但表头有三列，第一条订单只填了两列。日志里写着第 2 条记录只有 2 列，预期是 3 列。表头算第 1 条，所以我可以直接回到这条订单补上金额。

打开 `FAILED. See` 后面的日志，指出 `CSV record 2 has 2 fields. Expected 3.`。

## 三、文件不存在

```powershell
& $java CsvCollector.java --source '.\data\missing.csv'
"退出码 $LASTEXITCODE"
```

> 这次我填了一个不存在的文件路径。终端返回失败，退出码是 1。我打开这次的失败日志，可以看到系统记录了我输入的文件位置，并指出该文件找不到。

打开 `FAILED. See` 后面的日志。指给老师看正文里的 `FAILED`、`NoSuchFileException` 和 `missing.csv` 路径。

最后打开 `runs` 里的当天目录，按编号展示本次演示产生的三份日志。两次失败各有自己的日志，便于回头定位原因。
