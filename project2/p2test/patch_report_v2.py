# -*- coding: utf-8 -*-
"""按新代码更新 REPORT.md：抬头、Project 2 全部章节、映射表、AI 验证说明。"""
import pathlib

p = pathlib.Path("Final-2025211675/REPORT.md")
t = p.read_text(encoding="utf-8")

# ---------- 抬头 ----------
t = t.replace("- 姓名：\n- 学号：", "- 姓名：王鼎霖\n- 学号：2025211675")

old_env = ("Xerial `sqlite-jdbc-3.51.0.0.jar`（由教师统一提供，放在 `Project2/lib/`，不随包提交）")
new_env = ("Xerial `sqlite-jdbc-3.55.0.0-windows+mac.jar`（教师提供的小体积版本，随包提交于 `Project2/lib/`）")
assert old_env in t
t = t.replace(old_env, new_env)

# ---------- Project 2 主体 ----------
START = "## 2. Project 2：多用户即时通信系统"
END = "## 3. 功能、代码及验证证据映射"
i = t.index(START)
j = t.index(END)

SECTION2 = """## 2. Project 2：多用户即时通信系统

### 2.1 程序结构

四个包，客户端与服务器通过 `talk.common` 中的协议定义对接：

| 文件 | 类 / 记录 | 职责 |
| --- | --- | --- |
| `Project2/src/talk/common/Common.java` | `Common`、`Common.Message` | 协议常量（24 种消息类型、字段分隔符 `\\|`、项分隔符 `,`、字段内分隔符 `:`）、`encode` / `decode`、消息记录（含 `delivered`）与群会话前缀 `GROUP:`。 |
| `Project2/src/talk/server/Servers.java` | `Servers`、`ClientHandler`、`ChatStatus` | 入口与服务器主循环：初始化数据库、`ServerSocket(8888)`、`accept` 后每连接一个处理线程；`ClientHandler` 负责登录校验、在线表维护、私聊/群聊路由、离线消息补投、昵称与建群，`ChatStatus`（`ONLINE` / `OFFLINE` / `NOT_FOUND`）区分私聊的三种去向。 |
| `Project2/src/talk/server/Connect.java` | `Connect` | 一条已登录连接的写出封装，持有 socket、reader、writer、用户名与昵称，`send()` 把一条报文完整写出。 |
| `Project2/src/talk/db/Db.java` | `Db` | JDBC 访问：建表与预置账号；用户校验与昵称；消息写入/历史查询；离线消息（`delivered`、`lastlogintime`）；群的创建、成员与群名查询。 |
| `Project2/src/talk/client/Client.java` | `Client`、`Session`、`LoginTask`、`ReceiveThread`、`SendMessageThread`、`HistoryThread`、`SetNicknameThread`、`CreateGroupThread` | JavaFX 客户端：登录界面与主界面；会话模型（`chatMap` / `unreadMap` / `currentConv`）；每个网络动作各用一个线程，界面刷新统一走 `Platform.runLater`。 |

结构示意：

```text
客户端进程 (JavaFX)                            服务器进程
┌───────────────────────────────┐            ┌──────────────────────────────────────────┐
│ Client (FX Application)       │            │ Servers.main                              │
│  ├ 登录界面 → LoginTask        │──TCP:8888─▶│  ├ ServerSocket.accept()                  │
│  └ 主界面                      │            │  └ new ClientHandler(socket).start()      │
│      ├ ReceiveThread ──────────┼◀── 报文 ──│       ├ 登录：Db.verifyLogin + 昵称         │
│      ├ SendMessageThread ──────┼── 报文 ──▶│       ├ CHAT  → 在线? 转发 : 离线落库      │
│      ├ HistoryThread ──────────┼── 报文 ──▶│       ├ GCHAT → 群成员快照 + gmsg          │
│      └ SetNickname/CreateGroup ┼── 报文 ──▶│       ├ MAKE_GROUP / SETNICK → JDBC        │
│   会话模型：chatMap/unreadMap   │            │       └ 登录时补投 offmsg / goff           │
└───────────────────────────────┘            │  共享：writers: Map<用户名, Connect>      │
                                             └──────────────────────────────────────────┘
```

`ClientHandler` 是服务器核心：`run()` 先读并校验登录报文（`Db.verifyLogin`），成功后依次完成「登记在线表 → 回 `logok` → 广播在线列表 → 下发本人群列表 → 补投离线私聊与离线群消息 → 更新 `lastlogintime`」，然后进入「读一行、解码、按类型分发」的循环，直到 `bye` 或 `readLine()` 返回 `null`；`finally` 负责从在线表移除、更新 `lastlogintime`、广播新的在线列表并关闭资源。

### 2.2 通信协议

**成帧方式。** 一条业务报文占一行，以 `\\n` 结束；字段之间用 `\\|` 分隔，第一个字段是类型码，其后按固定顺序排列。列表型字段（在线用户、群列表、建群成员）在字段内部用 `,` 分隔，每一项再用 `:` 分隔键值。读写使用 `readLine()` / `write + newLine + flush`，因此**消息边界就是行边界**：一次 `readLine()` 恰好对应一条报文，TCP 的粘包与拆包由缓冲区按行组装解决，不需要长度前缀。代价是正文与名称里不能出现这三种分隔符。

**消息类型。**

| 类型码 | 字段顺序 | 方向 | 含义 |
| --- | --- | --- | --- |
| `login` | `username`, `password` | 客户端 → 服务器 | 登录，必须是连接后的第一条报文，且字段恰好 3 段 |
| `logok` | `username` | 服务器 → 客户端 | 登录成功 |
| `logfail` | `reason` | 服务器 → 客户端 | 登录失败，随后关闭连接 |
| `users` | `用户名:昵称`, … | 服务器 → 客户端 | 在线用户全量推送 |
| `groups` | `群id:群名`, … | 服务器 → 客户端 | 本人所在群的全量推送 |
| `chat` | `receiver`, `content` | 客户端 → 服务器 | 私聊 |
| `msg` | `sender`, `content` | 服务器 → 客户端 | 转发的私聊 |
| `chatoffline` | `receiver` | 服务器 → 客户端 | 对方不在线，消息已存库 |
| `chatfail` | `reason` | 服务器 → 客户端 | 私聊失败（如接收者不存在） |
| `offmsg` | `sender`, `content`, `time` | 服务器 → 客户端 | 登录时补投的离线私聊 |
| `gchat` | `groupid`, `content` | 客户端 → 服务器 | 群消息 |
| `gmsg` | `groupid`, `sender`, `content` | 服务器 → 客户端 | 转发的群消息 |
| `gchatfail` | `reason` | 服务器 → 客户端 | 群消息失败（非成员或群不存在） |
| `goff` | `groupid`, `sender`, `content`, `time` | 服务器 → 客户端 | 登录时补投的离线群消息 |
| `makegroup` | `groupname`, `成员,…` | 客户端 → 服务器 | 建群（群主必须在成员列表内） |
| `groupok` | `groupid`, `groupname` | 服务器 → 客户端 | 建群成功 |
| `groupfail` | `reason` | 服务器 → 客户端 | 建群失败 |
| `setnick` | `nickname` | 客户端 → 服务器 | 修改昵称 |
| `nickok` / `nickfail` | `nickname` / `reason` | 服务器 → 客户端 | 昵称修改结果 |
| `history` | 无字段 | 客户端 → 服务器 | 查询本人参与的历史 |
| `historyresult` | `sender`, `receiver`, `content`, `time` | 服务器 → 客户端 | 一条历史消息（毫秒时间戳） |
| `historyend` | 无字段 | 服务器 → 客户端 | 一次历史查询结束 |
| `bye` | 无字段 | 双向 | 关闭连接 |

**处理规则。**

1. 首条报文必须是 `login` 且恰好 3 段；否则回 `logfail|无效登录消息` 并关闭连接。
2. 登录校验在 `synchronized (writers)` 内完成：已在线回 `用户已登录，不能重复登录`；`Db.verifyLogin` 不通过回 `用户名或密码错误`。失败时不登记在线表，写完 `logfail` 即关闭。
3. 登录成功：登记 `Connect`（带昵称）→ 回 `logok` → 广播 `users`（`用户名:昵称`）→ 下发 `groups` → 补投未投递的私聊 `offmsg` → 按 `lastlogintime` 补投离线群消息 `goff` → 更新 `lastlogintime` → 把已投递的私聊标记 `delivered=1`。
4. `chat`：接收者在线 → 转发 `msg` 并写库（`delivered=1`）；接收者存在但离线 → 写库（`delivered=0`）并回 `chatoffline`；接收者不存在 → 回 `chatfail|接收者不存在`，不写库。
5. `gchat`：先用 `groupmember` 校验成员身份，非成员或群不存在回 `gchatfail|您不是群成员或群不存在`；合法则取群成员快照，向除发送者外的在线成员发 `gmsg`，并以 `receiver = "GROUP:<id>"` 写库。
6. `makegroup`：群名不能含分隔符、不能与已有群重名；成员必须都是已注册用户且必须包含发送者本人（群主）；成功后给所有在线成员重推 `groups`。
7. `setnick`：昵称不能为空、长度不超过 16、不能含分隔符；成功后更新 `user.nickname`、刷新本人 `Connect.nickname` 并重新广播 `users`。
8. `history` 不使用客户端携带的身份，查询依据是服务端会话中的用户名；私聊按 `sender` / `receiver` 匹配，群消息按「本人所在群」子查询匹配；结果条数不定，用 `historyend` 界定一次响应。
9. `bye` 或对端关闭（`readLine()` 返回 `null`）结束处理循环；`decode` 用 `Pattern.quote` 转义分隔符，Java `split` 会丢弃尾部空字段，因此 `history|` 与 `history` 解码结果相同。

### 2.3 关键技术说明

**多客户端并发。** 每连接一个线程：`accept()` 之后立即 `new ClientHandler(...).start()`，主循环继续接受连接。每个连接在自己的线程里阻塞于 `readLine()`，某个客户端等待数据不会影响其他人，满足 P2-F04。

**共享状态的两把锁。** `writers`（在线表）的所有读写都在 `synchronized (writers)` 内，广播时先在锁内复制快照、再在锁外逐个发送，避免持锁做阻塞 I/O；`Connect.send()` 是同步方法，保证同一条连接上被多个线程写入时不会把两条报文交织。

**JDBC 多表与事务。** 四张表在 `Db.init()` 里用 `CREATE TABLE IF NOT EXISTS` 建好，并用 `INSERT OR IGNORE` 写入预置账号。所有 SQL 都走 `PreparedStatement` 参数绑定，`Connection` / `Statement` / `ResultSet` 用 try-with-resources 关闭。建群要同时写 `chatgroup` 与多条 `groupmember`，因此 `createGroup` 关闭自动提交、成功才 `commit`、失败 `rollback`，避免出现「群建了但成员没写进去」的半成品。服务器侧对多步数据库操作统一用 `synchronized (db)` 串行化（例如「补投离线消息 → 更新 lastlogintime → 标记 delivered」这一组）。

**离线消息的状态机。** 私聊用 `message.delivered` 标记是否已投递：对方离线时写入 `delivered=0`，登录时 `fetchUndelivered` 取出、逐条 `offmsg` 下发，随后 `markDelivered` 置 1，因此只投递一次。群消息不维护每人的投递标记，而是用 `user.lastlogintime`：登录时取「上次登录之后、本人不在其中的群消息」补发 `goff`，首次登录（`lastlogintime=0`）不补发历史。

**群消息路由。** 群成员关系只存在 `groupmember` 表里，服务器每次发群消息都先查成员、再从 `writers` 取在线快照，只发给除发送者外的在线成员；不在线的成员不单独推送，靠离线补发覆盖。群消息在 `message` 表里用 `receiver = "GROUP:<id>"` 表示，历史查询据此把群消息归入对应群会话。

**昵称与在线列表。** 昵称保存在 `user.nickname`，登录时随 `Connect` 带入服务器，广播 `users` 时拼成 `用户名:昵称`；修改昵称写库后立即重新广播，所有客户端在线列表与会话标题同步更新。客户端用 `nameMap` 缓存，显示为 `昵称(账号)`。

**客户端会话模型。** 每个会话用键区分：私聊 `u:用户名`，群聊 `g:群id`。`chatMap` 保存每个会话的消息行，`unreadMap` 保存未读数，`currentConv` 记录当前打开会话。消息到达时：写入对应 `chatMap`，若不属于当前会话则未读数 +1 并刷新会话列表（cell factory 渲染成 `名称(n)`），属于当前会话则直接追加到消息区。切换会话时把该会话的未读清零，并重放 `chatMap` 中的内容——这就是「未读提示 + 会话切换」的实现方式（EXT-04）。

**JavaFX 线程与网络 I/O。** 六类操作都在后台线程执行，界面更新统一走 `Platform.runLater`：登录用 `Task<Session>`（`onSucceeded`/`onFailed` 回调本就在 FX 线程）、接收用常驻 `ReceiveThread`、发送/历史/改昵称/建群各用一个线程。消息区 `TextArea` 设为只读，只能由程序追加。接收线程捕获 `IOException` 或读到连接结束时禁用发送、历史、输入控件并关闭 socket。这套划分保证「等待网络数据」与「界面响应」互不阻塞（P2-F07）。

### 2.4 测试与验证

#### 2.4.1 必做测试记录（P2-T01～P2-T08）

测试分三部分，完整记录（断言原文、服务器日志、截图）见 `evidence/p2-tests.md`：协议级测试 `talk.p2test.P2Scenario` 直连真实服务器逐条断言；界面测试用鼠标键盘驱动真实 JavaFX 客户端并截图；重启测试在停止并重启服务器进程后再查历史。测试使用独立数据库，随包的 `Project2/database/talk.db` 未被写入。

| 测试 ID | 覆盖功能 | 操作步骤 | 实际结果 | 证据 | 结论 |
| --- | --- | --- | --- | --- | --- |
| P2-T01 | P2-F01 | 错误密码、不存在用户、首条报文非 `login`、缺字段、正确信息、重复登录 | 四种非法路径与重复登录均返回 `logfail`（`用户名或密码错误` / `无效登录消息` / `用户已登录，不能重复登录`），正确信息返回 `logok\\|Alice` | `evidence/p2-tests.md` P2-T01 | 通过 |
| P2-T02 | P2-F02、P2-F04 | 三个 JavaFX 客户端依次登录 | 在线列表依次为 `Alice:Apple` → `Bob:Bread,Alice:Apple` → `Bob:Bread,Alice:Apple,Charlie:Chocolate`，三端一致 | P2-T02；`screenshots/*-n04-online3.png` | 通过 |
| P2-T03 | P2-F03 | 协议级与界面级各发一条私聊；再发给不存在的用户 | 目标收到 `msg\\|Alice\\|…`，无关端 700 ms 内无线程报文；不存在的用户回 `chatfail\\|接收者不存在` | P2-T03；`screenshots/Bob-n05-sent.png` 等 | 通过 |
| P2-T04 | P2-F03、P2-F04 | 三人交错互发 4 条 | 4 条均只到达目标端，无关端未收到 | P2-T04 | 通过 |
| P2-T05 | P2-F02、P2-F04 | Charlie 发 `bye`；另一次直接结束客户端进程 | 两端收到 `users\\|Bob:Bread,Alice:Apple`；Bob→Alice 仍正常；日志 `User Charlie logged out.` | P2-T05；`screenshots/Alice-n10-offline-saved.png` | 通过 |
| P2-T06 | P2-F05 | 写入若干消息 → 查库 → 重启服务器 → 重新登录查询 | 重启后 Alice 仍能查到 5 条与重启前一致的消息，范围不变 | P2-T06 | 通过 |
| P2-T07 | P2-F06 | 三个用户分别查询历史 | Alice 5 条、Bob 4 条、Charlie 3 条，互不串台，字段完整 | P2-T07；`screenshots/Alice-n12-history.png` | 通过 |
| P2-T08 | P2-F07 | Alice 等待消息时先输入文字，Bob 再发新消息 | 输入框内容保留，消息区正确追加，控件均可用 | P2-T08；`screenshots/Alice-n06-*.png` | 通过 |

协议级断言两轮共 32 项（主阶段 25 项、重启后阶段 7 项）全部通过；断言原文见 `evidence/p2-tests.md` 附录。

#### 2.4.2 随包数据库中的实验数据

随包提交的 `Project2/database/talk.db`（与 2.4.1 的测试库不是同一文件）保留了 3 个账号、2 个群与 5 条消息，可作为数据库初始化材料：

| 表 | 内容 |
| --- | --- |
| `user` | Alice（Apple）、Bob（Bread）、Charlie（Chocolate），均带 `lastlogintime` |
| `chatgroup` / `groupmember` | 群 1「项目组」（Alice, Bob, Charlie）、群 2「test」（Alice, Bob） |
| `message` | 项目组群消息 2 条、Alice→Bob 私聊 1 条、test 群消息 2 条，`delivered` 均为 1 |

### 2.5 扩展功能（如果有）

在 L1 必做链路之外实现了 4 项 L2 扩展，验证记录见 `evidence/p2-features.md`：

| 编号 | 功能 | 实现要点 | 验证结果 |
| --- | --- | --- | --- |
| EXT-01 | JDBC 用户信息与昵称 | `user` 表存账号、密码、昵称与上次登录时间；登录改为查库校验；`SETNICK` 改昵称后写库并重新广播 | 协议 5 项断言 + 界面截图：改昵称后其他客户端在线列表实时更新为 `昵称(账号)` |
| EXT-02 | 群聊 | `chatgroup` / `groupmember` 两表；建群带事务；`GCHAT` 校验成员后向在线成员转发 `gmsg`，并在 `message` 表以 `GROUP:<id>` 落库 | 协议 7 项断言 + 界面截图：群成员收到群消息，发送者不回显，非成员被拒绝 |
| EXT-03 | 离线消息保存与上线获取 | 私聊离线存 `delivered=0`，登录补投 `offmsg` 后置 1；群消息按 `lastlogintime` 补投 `goff` | 协议 5 项断言 + 界面截图：离线提示「消息已保存」，重新登录收到离线私聊与离线群消息，且不重复投递 |
| EXT-04 | 未读提示与会话切换 | 客户端按会话键维护 `chatMap` / `unreadMap` / `currentConv`，会话列表渲染未读数，切换会话时清零并重放 | 界面截图：非当前会话显示 `(1)`，切换后清零并显示消息 |

P2-F08（配置文件与更完善的异常处理）未选做，端口与服务器管理仍是编译期常量。

"""

t = t[:i] + SECTION2 + t[j:]

# ---------- 映射表 ----------
old_map = """| P2-F01 | 已完成 | `Project2/src/talk/server/Servers.java` | `ClientHandler.run` 登录段、`ACCOUNTS`、`LOGOK` / `LOGFAIL` 分支 | P2-T01 | 2.4.1 节；`evidence/p2-tests.md` P2-T01 |"""
new_map = """| P2-F01 | 已完成 | `Project2/src/talk/server/Servers.java`、`Project2/src/talk/db/Db.java` | `ClientHandler.run` 登录段、`Db.verifyLogin`、`LOGOK` / `LOGFAIL` 分支 | P2-T01 | 2.4.1 节；`evidence/p2-tests.md` P2-T01 |"""
assert old_map in t
t = t.replace(old_map, new_map)

old_tail = """| P2-F08（选做） | 未选做 | — | — | — | — |
| EXT-01 及以后 | 无 | — | — | — | — |"""
new_tail = """| P2-F08（选做） | 未选做 | — | — | — | — |
| EXT-01 | 已完成 | `Project2/src/talk/db/Db.java`、`Project2/src/talk/server/Servers.java`、`Project2/src/talk/client/Client.java` | `Db.verifyLogin` / `getNickname` / `updateNickname`；`SETNICK` 分支；`SetNicknameThread` | P2-T01、EXT-01 | `evidence/p2-features.md` EXT-01；`screenshots/Charlie-n13-nick-dialog.png` 等 |
| EXT-02 | 已完成 | `Project2/src/talk/db/Db.java`、`Project2/src/talk/server/Servers.java`、`Project2/src/talk/client/Client.java` | `Db.createGroup` / `groupsOf` / `membersOf` / `groupName`；`MAKEGROUP` / `GCHAT` 分支；`CreateGroupThread` | EXT-02 | `evidence/p2-features.md` EXT-02；`screenshots/Bob-n08-group-sent.png` 等 |
| EXT-03 | 已完成 | `Project2/src/talk/db/Db.java`、`Project2/src/talk/server/Servers.java` | `Db.insert(..., delivered)` / `fetchUndelivered` / `markDelivered` / `getMessagesAfter` / `updateLastLoginTime`；登录补投段 | EXT-03 | `evidence/p2-features.md` EXT-03；`screenshots/Charlie-n11-offline-received.png` 等 |
| EXT-04 | 已完成 | `Project2/src/talk/client/Client.java` | `chatMap` / `unreadMap` / `currentConv`、`ensureConversation`、两个 `ListCell` 渲染器、`chatList` 选中监听 | EXT-04 | `evidence/p2-features.md` EXT-04；`screenshots/Bob-n07-unread.png` |"""
assert old_tail in t
t = t.replace(old_tail, new_tail)

# ---------- AI 验证说明 ----------
old_ai = ("P2 启动真实服务器与三个 JavaFX 客户端完成 P2-T01～T08：协议级断言两轮共 36 项全部通过，界面行为以截图记录，并在重启服务器后复查历史记录，结果见 2.4.1 节与 `evidence/p2-tests.md`。")
new_ai = ("P2 启动真实服务器与三个 JavaFX 客户端完成 P2-T01～T08 与 EXT-01～EXT-04：协议级断言 50 项（32 项必做 + 18 项扩展）全部通过，界面行为以 15 张截图记录，并在重启服务器后复查历史记录，结果见 2.4 节、2.5 节与 `evidence/p2-tests.md`、`evidence/p2-features.md`。")
assert old_ai in t
t = t.replace(old_ai, new_ai)

p.write_text(t, encoding="utf-8", newline="\n")
print("REPORT.md updated, lines =", len(t.splitlines()))
