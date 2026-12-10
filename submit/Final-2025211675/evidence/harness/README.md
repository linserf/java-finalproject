# 测试代码

本目录存放产生 `evidence/` 中测试结果的代码。它们**不属于提交的两个工程**，也不参与 VS Code 工程的构建（`Project1/.vscode/settings.json` 与 `Project2/.vscode/settings.json` 的 `java.project.sourcePaths` 都只有 `src`）。

| 子目录 | 内容 | 对应证据 |
| --- | --- | --- |
| `p1/` | 选做测试代码（包 `airline.optest`），含无同步对照副本 | `evidence/p1-t04.md`～`p1-t06.md` |
| `p2/` | 协议级测试客户端（包 `talk.p2test`）与界面驱动脚本 | `evidence/p2-tests.md`、`evidence/screenshots/` |

各子目录的 `README.md` 给出该组测试的编译与运行命令。统一前提：

- 使用与提交工程相同的 JDK：Azul Zulu 25（`C:\Program Files\Zulu\zulu-25`）。
- 所有命令都在**包根目录**（包含 `README.md`、`Project1/`、`Project2/` 的这一层）执行。
- 编译产物输出到 `evidence/harness/bin`，该目录重新编译时生成，不随包提供。

`p1/airline/optest/NoSyncFlight.java` 是**仅用于 P1-T06 对照实验**的无同步副本，它不是提交实现，也不能当作正确实现看待。
