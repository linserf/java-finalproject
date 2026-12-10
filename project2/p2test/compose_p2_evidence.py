# -*- coding: utf-8 -*-
"""生成 P2 的两份证据：p2-tests.md（T01～T08）与 p2-features.md（EXT-01～EXT-04）。"""
import pathlib
import sqlite3
import datetime

BASE = pathlib.Path("project2/p2test")
RAW = BASE / "raw"
OUT = pathlib.Path("Final-2025211675/evidence")
DB = BASE / "run" / "database" / "talk.db"


def read(name):
    p = RAW / name
    return p.read_text(encoding="utf-8").rstrip() if p.exists() else "（无输出）"


def fence(text):
    return "```text\n" + text + "\n```\n"


con = sqlite3.connect(str(DB))
users = con.execute("select username, password, nickname, lastlogintime from user order by username").fetchall()
groups = con.execute("select g.groupid, g.groupname, g.admin, group_concat(m.member) "
                     "from chatgroup g left join groupmember m on g.groupid=m.groupid "
                     "group by g.groupid order by g.groupid").fetchall()
msgs = con.execute("select id, sender, receiver, content, time, delivered from message order by id").fetchall()
con.close()

user_table = ["| username | 昵称 nickname | 上次登录 lastlogintime |", "| --- | --- | ---: |"]
for u in users:
    user_table.append("| %s | %s | %d |" % (u[0], u[2], u[3]))
user_table = "\n".join(user_table)

group_table = ["| groupid | 群名 | 群主 admin | 成员 |", "| ---: | --- | --- | --- |"]
for g in groups:
    group_table.append("| %s | %s | %s | %s |" % (g[0], g[1], g[2], g[3]))
group_table = "\n".join(group_table)

msg_table = ["| id | sender | receiver | content | time | delivered |", "| ---: | --- | --- | --- | --- | ---: |"]
for m in msgs:
    ts = datetime.datetime.fromtimestamp(m[4] / 1000).strftime("%H:%M:%S")
    msg_table.append("| %d | %s | %s | %s | %s | %d |" % (m[0], m[1], m[2], m[3], ts, m[5]))
msg_table = "\n".join(msg_table)

HEAD_TESTS = """# P2 测试记录（P2-T01～P2-T08）

本文件记录 Project 2 必做测试的实际执行情况。测试分三部分：

1. **协议级测试**（`talk.p2test.P2Scenario`）：按 `talk.common.Common` 的行协议直连真实服务器，逐条断言收发报文，核对登录、在线列表、私聊路由、断开处理、历史查询的**内容与范围**。
2. **界面测试**：启动真实 JavaFX 客户端，用鼠标点击与键盘输入驱动界面并截图（截图见 `screenshots/`）。
3. **重启测试**：停止并重启服务器进程后再次查询历史，核对持久化。

## 测试环境与数据

| 项目 | 实际值 |
| --- | --- |
| JDK | Azul Zulu 25.0.5.1（`25.0.5.1+2-LTS`，含 JavaFX 25.0.5） |
| JDBC 驱动 | Xerial `sqlite-jdbc-3.55.0.0-windows+mac.jar`（教师提供的小体积版本，随包提交） |
| 操作系统 | Windows，屏幕 1707×1067 物理像素（150% 缩放） |
| 服务器 | `talk.server.Servers`，监听 `127.0.0.1:8888` |
| 数据库 | **独立测试库**（临时工作目录下的 `database/talk.db`，测试前为空，由 `Db.init()` 建表） |
| 提交包内的 `Project2/database/talk.db` | 未被本次测试写入，保留原有实验数据 |
| 测试账号 | `Alice/password1`（昵称 Apple）、`Bob/password2`（Bread）、`Charlie/password3`（Chocolate） |

## P2-T01：合法与非法登录

- 操作步骤：依次尝试 ① 错误密码；② 不存在的用户；③ 首条报文不是 `login`；④ 登录缺字段；⑤ 正确信息；⑥ 已在线时用另一条连接重复登录。
- 预期结果：①～④、⑥ 被拒绝并返回 `logfail`，⑤ 成功并返回 `logok`。

| 场景 | 发出的报文 | 服务器返回 | 结论 |
| --- | --- | --- | --- |
| 错误密码 | `login\\|Alice\\|wrong-password` | `logfail\\|用户名或密码错误` | 通过 |
| 不存在的用户 | `login\\|Nobody\\|password1` | `logfail\\|用户名或密码错误` | 通过 |
| 首条报文非 login | `hello\\|not-a-login` | `logfail\\|无效登录消息` | 通过 |
| 登录缺字段 | `login\\|Alice` | `logfail\\|无效登录消息` | 通过 |
| 正确信息 | `login\\|Alice\\|password1` | `logok\\|Alice` | 通过 |
| 重复登录 | 第二条连接 `login\\|Alice\\|password1` | `logfail\\|用户已登录，不能重复登录` | 通过 |

登录信息现在由 `user` 表校验（`Db.verifyLogin`），不再是内存常量。

- 结论：通过。

## P2-T02：三个客户端同时在线，在线列表正确

- 操作步骤：三个 JavaFX 客户端依次以 Alice、Bob、Charlie 登录，观察各端在线列表。
- 预期结果：三端都看到三个用户，并显示昵称。

| 客户端 | 登录后看到的在线列表（username:nickname） | 结论 |
| --- | --- | --- |
| Alice | `Alice:Apple` → `Bob:Bread,Alice:Apple` → `Bob:Bread,Alice:Apple,Charlie:Chocolate` | 通过 |
| Bob | `Bob:Bread,Alice:Apple,Charlie:Chocolate` | 通过 |
| Charlie | `Bob:Bread,Alice:Apple,Charlie:Chocolate` | 通过 |

界面证据（三个真实客户端，左侧在线列表显示「昵称(账号)」）：

![Alice 在线列表](screenshots/Alice-n04-online3.png)

![Bob 在线列表](screenshots/Bob-n04-online3.png)

![Charlie 在线列表](screenshots/Charlie-n04-online3.png)

- 结论：通过。

## P2-T03：定向私聊，非目标客户端不收到

- 操作步骤：① 协议级：Alice 向 Bob 发送 `T03-private-from-Alice`；② 界面级：在 Bob 的客户端中点击在线列表里的 Alice，输入 `T03-GUI-Bob-to-Alice` 后点「发送」。
- 预期结果：目标收到，无关客户端不收到。

| 观察对象 | 实际结果 | 结论 |
| --- | --- | --- |
| 目标 Bob（协议级） | 收到 `msg\\|Alice\\|T03-private-from-Alice` | 通过 |
| 无关 Charlie | 700 ms 窗口内未收到任何 `msg` | 通过 |
| 收件人不存在 | Alice 发给 `Nobody` 收到 `chatfail\\|接收者不存在` | 通过 |
| 界面级 | Bob 界面出现 `我：T03-GUI-Bob-to-Alice`，Alice 界面出现 `Bread(Bob):T03-GUI-Bob-to-Alice` | 通过 |

![Bob 发送私聊](screenshots/Bob-n05-sent.png)

![Alice 收到私聊](screenshots/Alice-n05-received.png)

- 结论：通过。

## P2-T04：三个客户端交错收发

- 操作步骤：Bob→Charlie、Charlie→Alice、Alice→Charlie、Bob→Alice 依次各发一条，并在其中一条后检查第三个客户端。

| 发送方 → 接收方 | 接收端收到的报文 | 无关端检查 | 结论 |
| --- | --- | --- | --- |
| Bob → Charlie | `msg\\|Bob\\|T04-B-to-C` | Alice 500 ms 内未收到 | 通过 |
| Charlie → Alice | `msg\\|Charlie\\|T04-C-to-A` | — | 通过 |
| Alice → Charlie | `msg\\|Alice\\|T04-A-to-C` | — | 通过 |
| Bob → Alice | `msg\\|Bob\\|T04-B-to-A` | — | 通过 |

- 结论：通过。交错发送时消息只到达目标客户端。

## P2-T05：客户端退出后在线状态更新

- 操作步骤：① 协议级：Charlie 发送 `bye` 并关闭连接；② 界面级：直接结束 Charlie 的客户端进程（服务器读到 EOF）。
- 预期结果：服务器更新在线列表，其余客户端继续通信。

| 观察对象 | 实际结果 | 结论 |
| --- | --- | --- |
| Alice 收到的更新 | `users\\|Bob:Bread,Alice:Apple` | 通过 |
| Bob 收到的更新 | `users\\|Bob:Bread,Alice:Apple` | 通过 |
| 退出后继续通信 | Bob→Alice 发送 `T05-after-Charlie-left`，Alice 正常收到 | 通过 |
| 服务器日志 | `User Charlie logged out.` / `Current online users: Bob, Alice` | 通过 |
| 界面级 | Charlie 进程结束（无 `bye`）后，Alice 的在线列表只剩 Bob、Alice | 通过 |

![Charlie 断开后 Alice 的在线列表](screenshots/Alice-n10-offline-saved.png)

- 说明：界面这一次是**进程被结束**（未发 `bye`），服务器通过 `readLine()` 返回 `null` 发现断开，属于 L1 要求的 EOF 处理。
- 结论：通过。

## P2-T06：消息持久化，服务器重启后仍可查询

- 操作步骤：① 发送若干消息后查库；② 停止服务器进程，用同一数据库重启；③ 用 Alice 重新登录并查询历史。
- 预期结果：重启前写入的消息重启后仍在，查询范围不变。

重启后实际结果：

| 查询者 | 查到的条数 | 内容 | 结论 |
| --- | ---: | --- | --- |
| Alice | 5 | T03-private-from-Alice、T04-C-to-A、T04-A-to-C、T04-B-to-A、T05-after-Charlie-left | 通过（与重启前一致） |

- 每条记录都带发送者、接收者、正文、时间戳；重启后 Alice 的历史仍不含 Bob→Charlie 的消息。
- 证据：`evidence/p2-tests.md` 附录中的 `p2-main.out` 与 `p2-restart.out`。
- 结论：通过。数据确实落在 SQLite 文件中，而不是服务器内存里。

## P2-T07：各用户查询自己参与的历史会话

- 操作步骤：Alice、Bob、Charlie 分别查询（协议级），并在界面点击「历史记录」（界面级）。
- 预期结果：只看到自己参与的消息，看不到无关私聊。

| 查询者 | 返回条数 | 无关消息检查 | 结论 |
| --- | ---: | --- | --- |
| Alice | 5 | 未出现 `T04-B-to-C`（Bob→Charlie） | 通过 |
| Bob | 4 | 未出现 `T04-A-to-C`（Alice→Charlie） | 通过 |
| Charlie | 3 | 未出现 Alice↔Bob 的消息 | 通过 |

界面证据（Alice 选中 Bob 会话后点「历史记录」，历史按会话归档并带时间）：

![Alice 界面查询历史](screenshots/Alice-n12-history.png)

- 结论：通过。查询以服务端会话中的用户名为依据，客户端不能指定他人身份。

## P2-T08：等待网络消息期间界面仍可响应

- 操作步骤：Alice 的客户端在等待消息时先在输入框键入 `T08-typing-while-waiting` 但不发送；Bob 再发来一条 `T08-second-message`。
- 预期结果：输入框内容保留，新消息到达后正确显示，界面不卡死。

| 观察对象 | 实际结果 | 结论 |
| --- | --- | --- |
| 输入框 | 仍保留 `T08-typing-while-waiting` | 通过 |
| 消息区 | 追加显示 `Bread(Bob):T08-second-message` | 通过 |
| 控件状态 | 发送、历史、昵称、建群按钮与两个列表均可用 | 通过 |

![Alice 等待期间输入](screenshots/Alice-n06-typing.png)

![收到新消息后输入框内容仍在](screenshots/Alice-n06-after-incoming.png)

- 结论：通过。接收线程阻塞在 `readLine()` 时 JavaFX Application Thread 未被占用，界面更新通过 `Platform.runLater` 完成。

## 补充说明与限制

- 协议级断言两轮共 32 项（主阶段 25 项、重启后阶段 7 项），全部通过，原文见附录。
- 界面测试用鼠标点击与键盘输入驱动真实客户端进程，截图即运行画面。
- 未覆盖：网络层异常断开（拔网线一类）、长时间并发压力运行。
- 运行 JavaFX 时 JDK 会打印 native-access 警告，属提示信息，不影响功能。

## 附录：完整原始输出

### 协议级主阶段（P2-T01～T05、T07）

"""

HEAD_FEATURES = """# P2 扩展功能测试记录（EXT-01～EXT-04）

本文件记录 Project 2 选做扩展的实际验证：JDBC 用户信息与昵称、群聊、离线消息、未读提示与会话切换。协议级部分由 `talk.p2test.P2Features` 自动断言，界面部分用真实客户端截图。

## EXT-01：用 JDBC 保存和管理用户信息、昵称

- 实现：`user(username, password, nickname, lastlogintime)` 表；`Db.verifyLogin` 校验登录，`Db.getNickname` / `Db.updateNickname` 读写昵称，`NICKOK` / `NICKFAIL` 返回结果，改昵称后服务器重新广播在线列表。
- 操作步骤：Alice 把昵称改成 `AliceNew`；再试空昵称、超长昵称；最后改回 `Apple`；界面中用「设置昵称」对话框把 Charlie 改成 `Choco2`。

| 场景 | 实际结果 | 结论 |
| --- | --- | --- |
| 修改昵称 | `nickok\\|AliceNew`，Bob 收到 `users\\|Bob:Bread,Alice:AliceNew,Charlie:Chocolate` | 通过 |
| 空昵称 | `nickfail\\|昵称不能为空` | 通过 |
| 超过 16 字符 | `nickfail\\|昵称包含非法字符或长度超过16个字符` | 通过 |
| 改回 | `nickok\\|Apple` | 通过 |
| 界面级 | 昵称对话框确认后，Alice 在线列表实时变为 `Choco2(Charlie)` | 通过 |

![修改昵称对话框](screenshots/Charlie-n13-nick-dialog.png)

![昵称变更实时广播到其他客户端](screenshots/Alice-n14-nick-broadcast.png)

- 结论：通过。昵称持久化在 `user` 表中，登录时随 `users` 广播带给所有客户端。

## EXT-02：群聊

- 实现：`chatgroup(groupid, groupname, admin)` + `groupmember(groupid, member)` 两张表；`makegroup` 建群（建群者是群主且必须在成员列表里），`groups` 下发本人所在群，`gchat` / `gmsg` 收发群消息，群消息以 `receiver = "GROUP:<id>"` 存进 `message` 表。
- 操作步骤：Alice 建群 `TestGroup`，成员 Alice、Bob、Charlie；Bob 在群里发消息；Bob 向不存在的群发消息；界面中 Bob 在 TestGroup 会话里发送 `EXT02-GUI-group-hello`。

| 场景 | 实际结果 | 结论 |
| --- | --- | --- |
| 建群 | `groupok\\|1\\|TestGroup` | 通过 |
| 群列表 | Bob、Charlie 均收到 `groups\\|1:TestGroup` | 通过 |
| 群消息路由 | Alice、Charlie 收到 `gmsg\\|1\\|Bob\\|EXT02-B-to-group`；发送者本人不收到自己的群消息 | 通过 |
| 非成员/不存在群 | `gchatfail\\|您不是群成员或群不存在` | 通过 |
| 界面级 | Bob 界面显示 `我：EXT02-GUI-group-hello`，Alice 的 TestGroup 会话显示 `群消息：Bread(Bob):EXT02-GUI-group-hello` | 通过 |

![Bob 在群里发消息](screenshots/Bob-n08-group-sent.png)

![Alice 收到群消息](screenshots/Alice-n09-group-content.png)

- 结论：通过。

## EXT-03：离线消息保存与上线后获取

- 实现：私聊时若接收者不在线，`Db.insert(..., delivered=0)` 落库并回 `chatoffline`；登录时 `Db.fetchUndelivered` 取出并逐条 `offmsg` 下发，随后 `Db.markDelivered` 置 1，保证只投递一次。群消息以 `receiver = "GROUP:<id>"` 落库，登录时 `Db.getMessagesAfter(username, lastlogintime)` 取上次登录之后的群消息，用 `goff` 补发。
- 操作步骤：Charlie 下线；Alice 给 Charlie 发私聊并往群里发一条；Charlie 重新登录；再退出登录一次，确认不重复投递。

| 场景 | 实际结果 | 结论 |
| --- | --- | --- |
| 给离线用户发私聊 | Alice 收到 `chatoffline\\|Charlie`，消息以 `delivered=0` 落库 | 通过 |
| 离线群消息 | 库中出现 `receiver=GROUP:1` 的记录，在线成员 Bob 照常收到 `gmsg` | 通过 |
| 重新登录 | Charlie 收到 `offmsg\\|Alice\\|EXT03-offline-private\\|...` 与 `goff\\|1\\|Alice\\|EXT03-offline-group\\|...` | 通过 |
| 再次登录 | 900 ms 内未再收到 `offmsg`（已标记 delivered） | 通过 |
| 界面级 | Alice 界面显示「Chocolate(Charlie)离线，消息已保存」；Charlie 重新登录后显示「离线私聊消息 Alice:EXT03-GUI-offline (…时间…)」 | 通过 |

![Alice 给离线用户发消息](screenshots/Alice-n10-offline-saved.png)

![Charlie 重新登录后收到离线消息](screenshots/Charlie-n11-offline-received.png)

- 结论：通过。

## EXT-04：未读消息提示与会话切换

- 实现：客户端按会话键（`u:用户名` / `g:群id`）维护 `chatMap` 与 `unreadMap`；消息到达时若不属于当前会话则未读数 +1，会话列表显示 `(n)`；切换会话时清零并重绘消息区。
- 操作步骤：Bob 切到 TestGroup 会话；Charlie 给 Bob 发私聊 `EXT04-unread-test`。
- 实际结果：Bob 的会话列表出现 `Chocolate(Charlie)(1)`，当前会话 TestGroup 未被打断；点击该会话即可清零并显示消息。

![未读提示：非当前会话显示 (1)](screenshots/Bob-n07-unread.png)

- 结论：通过。

## 测试库中的最终数据

用户表（`user`）：

%s

群表（`chatgroup` / `groupmember`）：

%s

消息表（`message`，`delivered=0` 表示离线未投递）：

%s

## 附录：扩展功能协议级输出

%s
"""

tests = [HEAD_TESTS, fence(read("p2-main.out")),
         "\n### 重启后阶段（P2-T06）\n", fence(read("p2-restart.out")),
         "\n### 服务器控制台\n",
         fence("【主阶段】\n" + read("server-phase1.log")
               + "\n\n【重启后阶段】\n" + read("server-phase2.log")
               + "\n\n【界面阶段】\n" + read("server-gui.log"))]

features = [HEAD_FEATURES % (user_table, group_table, msg_table, fence(read("p2-features.out")))]

(OUT / "p2-tests.md").write_text("\n".join(tests) + "\n", encoding="utf-8", newline="\n")
(OUT / "p2-features.md").write_text("\n".join(features) + "\n", encoding="utf-8", newline="\n")
print("written p2-tests.md and p2-features.md")
