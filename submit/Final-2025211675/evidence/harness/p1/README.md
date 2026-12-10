# P1 选做测试代码（P1-T04 / T05 / T06）

这些类产生 `evidence/p1-t04.md`、`p1-t05.md`、`p1-t06.md` 中的结果，**不是 Project1 的提交实现**，也不参与工程构建（`Project1/.vscode/settings.json` 的 `java.project.sourcePaths` 只包含 `src`）。

## 文件

| 文件 | 作用 |
| --- | --- |
| `airline/optest/Target.java` | 被测目标接口（`book` / `cancel` / `check` / 状态读取），让同一套驱动能压到两个实现上 |
| `airline/optest/SyncTarget.java` | 适配提交版本 `airline.Flight`，不加锁、不改行为；有效订单数从 `print()` 的文本读取，避免为测试而改动提交版源码 |
| `airline/optest/NoSyncFlight.java` | **仅用于 P1-T06 对照实验**：与 `Flight` 逐行相同，唯一区别是删除全部 `synchronized`。它不是提交实现 |
| `airline/optest/Driver.java` | 并发驱动，复现 `App` + `Passenger` 的启动顺序与「每次操作后 `check()`」的行为 |
| `airline/optest/T04IllegalOps.java` | P1-T04：未订票退票、重复退票、`book(null)`、售罄后非法退票，单线程顺序执行 |
| `airline/optest/T05Repeated.java` | P1-T05：4 组输入条件 × 20 轮并发运行 |
| `airline/optest/T06RaceCompare.java` | P1-T06：同步与无同步两版本在同一负载下的对照 |

## 复现命令（在包根目录执行）

```powershell
javac -encoding UTF-8 -d evidence/harness/bin Project1/src/airline/App.java Project1/src/airline/Flight.java Project1/src/airline/Passenger.java evidence/harness/p1/airline/optest/Target.java evidence/harness/p1/airline/optest/SyncTarget.java evidence/harness/p1/airline/optest/NoSyncFlight.java evidence/harness/p1/airline/optest/Driver.java evidence/harness/p1/airline/optest/T04IllegalOps.java evidence/harness/p1/airline/optest/T05Repeated.java evidence/harness/p1/airline/optest/T06RaceCompare.java
java -cp evidence/harness/bin airline.optest.T04IllegalOps
java -cp evidence/harness/bin airline.optest.T05Repeated
java -cp evidence/harness/bin airline.optest.T06RaceCompare
```

- `evidence/harness/bin/` 为编译产物，重新编译时生成，不随包提供。
- P1-T05 另外包含「提交版本入口 `airline.App` 连续运行 5 次」，即反复执行 `java -cp evidence/harness/bin airline.App`。
- P1-T06 的结果与线程调度有关，每次运行的轮次与数值可能不同；`evidence/p1-t06.md` 记录的是三次独立运行的完整结果。
