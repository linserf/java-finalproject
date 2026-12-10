# -*- coding: utf-8 -*-
"""把 REPORT.md 的 P2 映射行与 AI 验证行从「待补」改为实际证据位置。"""
import pathlib

p = pathlib.Path("Final-学号/REPORT.md")
t = p.read_text(encoding="utf-8")

pairs = [
    (
        "| P2-F01 | 已完成 | `Project2/src/talk/server/Servers.java` | `ClientHandler.run` 登录段、`ACCOUNTS`、`LOGOK` / `LOGFAIL` 分支 | P2-T01 | 待补（2.4.1） |",
        "| P2-F01 | 已完成 | `Project2/src/talk/server/Servers.java` | `ClientHandler.run` 登录段、`ACCOUNTS`、`LOGOK` / `LOGFAIL` 分支 | P2-T01 | 2.4.1 节；`evidence/p2-tests.md` P2-T01 |",
    ),
    (
        "| P2-F02 | 已完成 | `Project2/src/talk/server/Servers.java` | `broadcastUsers(Map)`、`run` 的 `finally` 清理块 | P2-T02、P2-T05 | 待补（2.4.1） |",
        "| P2-F02 | 已完成 | `Project2/src/talk/server/Servers.java` | `broadcastUsers(Map)`、`run` 的 `finally` 清理块 | P2-T02、P2-T05 | 2.4.1 节；`evidence/p2-tests.md` P2-T02、P2-T05；`evidence/screenshots/` |",
    ),
    (
        "| P2-F03 | 已完成 | `Project2/src/talk/server/Servers.java`、`Project2/src/talk/server/Connect.java` | `ClientHandler.run` 的 `CHAT` 分支、`writers.get(receiver)`、`Connect.send` | P2-T03、P2-T04 | 待补（2.4.1） |",
        "| P2-F03 | 已完成 | `Project2/src/talk/server/Servers.java`、`Project2/src/talk/server/Connect.java` | `ClientHandler.run` 的 `CHAT` 分支、`writers.get(receiver)`、`Connect.send` | P2-T03、P2-T04 | 2.4.1 节；`evidence/p2-tests.md` P2-T03、P2-T04 |",
    ),
    (
        "| P2-F04 | 已完成 | `Project2/src/talk/server/Servers.java` | `main` 的 `accept()` 循环、`new ClientHandler(...).start()` | P2-T02、P2-T04 | 待补（2.4.1） |",
        "| P2-F04 | 已完成 | `Project2/src/talk/server/Servers.java` | `main` 的 `accept()` 循环、`new ClientHandler(...).start()` | P2-T02、P2-T04 | 2.4.1 节；`evidence/p2-tests.md` P2-T02、P2-T04 |",
    ),
    (
        "| P2-F05 | 已完成 | `Project2/src/talk/db/Db.java`、`Project2/src/talk/server/Servers.java` | `Db.init()`、`Db.insert(...)`；`CHAT` 分支中的写入调用 | P2-T06 | 部分：2.4.2 节与 `Project2/database/talk.db`；完整记录待补 |",
        "| P2-F05 | 已完成 | `Project2/src/talk/db/Db.java`、`Project2/src/talk/server/Servers.java` | `Db.init()`、`Db.insert(...)`；`CHAT` 分支中的写入调用 | P2-T06 | 2.4.1 节；`evidence/p2-tests.md` P2-T06 |",
    ),
    (
        "| P2-F06 | 已完成 | `Project2/src/talk/db/Db.java`、`Project2/src/talk/server/Servers.java`、`Project2/src/talk/client/Client.java` | `Db.search(...)`；`HISTORY` 分支；`HistoryThread`、`ReceiveThread` 的 `HISTORYRESULT` / `HISTORYEND` 处理 | P2-T07 | 部分：2.4.2 节与 `Project2/database/talk.db`；完整记录待补 |",
        "| P2-F06 | 已完成 | `Project2/src/talk/db/Db.java`、`Project2/src/talk/server/Servers.java`、`Project2/src/talk/client/Client.java` | `Db.search(...)`；`HISTORY` 分支；`HistoryThread`、`ReceiveThread` 的 `HISTORYRESULT` / `HISTORYEND` 处理 | P2-T07 | 2.4.1 节；`evidence/p2-tests.md` P2-T07；`evidence/screenshots/Charlie-17-history.png` |",
    ),
    (
        "| P2-F07 | 已完成 | `Project2/src/talk/client/Client.java` | `LoginTask`、`ReceiveThread`、`SendMessageThread`、`Platform.runLater` 调用、`onDisconnected` | P2-T08 | 待补（2.4.1） |",
        "| P2-F07 | 已完成 | `Project2/src/talk/client/Client.java` | `LoginTask`、`ReceiveThread`、`SendMessageThread`、`Platform.runLater` 调用、`onDisconnected` | P2-T08 | 2.4.1 节；`evidence/p2-tests.md` P2-T08；`evidence/screenshots/Bob-12-typing.png` 等 |",
    ),
    (
        "路径以提交包根目录（`Final-学号/`）为基准。P1 证据文件中的控制台输出对应 `Project1/src/` 下的实现；P2 的测试记录在 2.4.1 节中待补。",
        "路径以提交包根目录（`Final-学号/`）为基准。P1 证据文件中的控制台输出对应 `Project1/src/` 下的实现；P2 的测试记录与截图见 2.4.1 节与 `evidence/p2-tests.md`。",
    ),
    (
        "P2 在本机启动服务器与多个客户端进行联调，`talk.db` 中保留了 Alice、Bob、Charlie 之间的测试消息（见 2.4.2 节）。P2 必做测试的逐项观察记录尚未整理归档，已在 2.4.1 节如实留空，不以预期结果替代。",
        "P2 启动真实服务器与三个 JavaFX 客户端完成 P2-T01～T08：协议级断言两轮共 36 项全部通过，界面行为以截图记录，并在重启服务器后复查历史记录，结果见 2.4.1 节与 `evidence/p2-tests.md`。",
    ),
]

for old, new in pairs:
    if old not in t:
        raise SystemExit("NOT FOUND: " + old[:70])
    t = t.replace(old, new)

p.write_text(t, encoding="utf-8", newline="\n")
print("updated REPORT.md:", len(pairs), "replacements")
