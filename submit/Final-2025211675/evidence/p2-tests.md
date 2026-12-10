# P2 测试记录（P2-T01～P2-T08）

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
| 错误密码 | `login\|Alice\|wrong-password` | `logfail\|用户名或密码错误` | 通过 |
| 不存在的用户 | `login\|Nobody\|password1` | `logfail\|用户名或密码错误` | 通过 |
| 首条报文非 login | `hello\|not-a-login` | `logfail\|无效登录消息` | 通过 |
| 登录缺字段 | `login\|Alice` | `logfail\|无效登录消息` | 通过 |
| 正确信息 | `login\|Alice\|password1` | `logok\|Alice` | 通过 |
| 重复登录 | 第二条连接 `login\|Alice\|password1` | `logfail\|用户已登录，不能重复登录` | 通过 |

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
| 目标 Bob（协议级） | 收到 `msg\|Alice\|T03-private-from-Alice` | 通过 |
| 无关 Charlie | 700 ms 窗口内未收到任何 `msg` | 通过 |
| 收件人不存在 | Alice 发给 `Nobody` 收到 `chatfail\|接收者不存在` | 通过 |
| 界面级 | Bob 界面出现 `我：T03-GUI-Bob-to-Alice`，Alice 界面出现 `Bread(Bob):T03-GUI-Bob-to-Alice` | 通过 |

![Bob 发送私聊](screenshots/Bob-n05-sent.png)

![Alice 收到私聊](screenshots/Alice-n05-received.png)

- 结论：通过。

## P2-T04：三个客户端交错收发

- 操作步骤：Bob→Charlie、Charlie→Alice、Alice→Charlie、Bob→Alice 依次各发一条，并在其中一条后检查第三个客户端。

| 发送方 → 接收方 | 接收端收到的报文 | 无关端检查 | 结论 |
| --- | --- | --- | --- |
| Bob → Charlie | `msg\|Bob\|T04-B-to-C` | Alice 500 ms 内未收到 | 通过 |
| Charlie → Alice | `msg\|Charlie\|T04-C-to-A` | — | 通过 |
| Alice → Charlie | `msg\|Alice\|T04-A-to-C` | — | 通过 |
| Bob → Alice | `msg\|Bob\|T04-B-to-A` | — | 通过 |

- 结论：通过。交错发送时消息只到达目标客户端。

## P2-T05：客户端退出后在线状态更新

- 操作步骤：① 协议级：Charlie 发送 `bye` 并关闭连接；② 界面级：直接结束 Charlie 的客户端进程（服务器读到 EOF）。
- 预期结果：服务器更新在线列表，其余客户端继续通信。

| 观察对象 | 实际结果 | 结论 |
| --- | --- | --- |
| Alice 收到的更新 | `users\|Bob:Bread,Alice:Apple` | 通过 |
| Bob 收到的更新 | `users\|Bob:Bread,Alice:Apple` | 通过 |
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


```text
===== P2 协议级测试：第一阶段（T01～T05、T07） =====
[PASS] P2-T01 错误密码被拒绝  (logfail|用户名或密码错误)
[PASS] P2-T01 不存在的用户被拒绝  (logfail|用户名或密码错误)
[PASS] P2-T01 首条报文不是 login 时被拒绝  (logfail|无效登录消息)
[PASS] P2-T01 登录报文缺字段时被拒绝  (logfail|无效登录消息)
[PASS] P2-T01 Alice 正确信息登录成功  (logok|Alice)
[PASS] P2-T02 登录后在线列表只有 Alice，且带昵称  (users={Alice=Apple})
[PASS] P2-T02 Bob 登录成功  (logok|Bob)
[PASS] P2-T02 Alice 看到 Bob 上线（含昵称 Bread）  (users={Bob=Bread, Alice=Apple})
[PASS] P2-T02 Bob 看到在线列表  (users={Bob=Bread, Alice=Apple})
[PASS] P2-T02 Charlie 登录成功  (logok|Charlie)
[PASS] P2-T02 三个客户端同时在线且列表一致  (Alice={Bob=Bread, Alice=Apple, Charlie=Chocolate} Bob={Bob=Bread, Alice=Apple, Charlie=Chocolate} Charlie={Bob=Bread, Alice=Apple, Charlie=Chocolate})
[PASS] P2-T01 同一账号重复登录被拒绝  (logfail|用户已登录，不能重复登录)
[PASS] P2-T03 目标客户端 Bob 收到私聊  (msg|Alice|T03-private-from-Alice)
[PASS] P2-T03 无关客户端 Charlie 未收到该私聊  (（超时未收到）)
[PASS] P2-T01/F03 接收者不存在时返回 chatfail  (chatfail|接收者不存在)
[PASS] P2-T04 Bob→Charlie 送达  (msg|Bob|T04-B-to-C)
[PASS] P2-T04 无关客户端 Alice 未收到 Bob→Charlie  (（超时未收到）)
[PASS] P2-T04 Charlie→Alice 送达  (msg|Charlie|T04-C-to-A)
[PASS] P2-T04 Alice→Charlie 送达  (msg|Alice|T04-A-to-C)
[PASS] P2-T04 Bob→Alice 送达  (msg|Bob|T04-B-to-A)
[PASS] P2-T05 Charlie 退出后在线列表被更新  (Alice={Bob=Bread, Alice=Apple} Bob={Bob=Bread, Alice=Apple})
[PASS] P2-T05 其他客户端继续正常工作  (msg|Bob|T05-after-Charlie-left)
[PASS] P2-T07 历史查询返回 Alice 参与的私聊  (条数=5，内容=[T03-private-from-Alice, T04-A-to-C, T04-B-to-A, T04-C-to-A, T05-after-Charlie-left])
[PASS] P2-T07 不返回与自己无关的私聊（T04-B-to-C）  (内容=[T03-private-from-Alice, T04-A-to-C, T04-B-to-A, T04-C-to-A, T05-after-Charlie-left])
[PASS] P2-T07 每条记录的发送者或接收者都是 Alice，且字段完整  (条数=5)

[Alice] 本次连接收到的全部报文：
  logok|Alice
  users|Alice:Apple
  groups|
  users|Bob:Bread,Alice:Apple
  users|Bob:Bread,Alice:Apple,Charlie:Chocolate
  chatfail|接收者不存在
  msg|Charlie|T04-C-to-A
  msg|Bob|T04-B-to-A
  users|Bob:Bread,Alice:Apple
  msg|Bob|T05-after-Charlie-left
  historyresult|Alice|Bob|T03-private-from-Alice|1796902324852
  historyresult|Charlie|Alice|T04-C-to-A|1796902326056
  historyresult|Bob|Alice|T04-B-to-A|1796902326056
  historyresult|Alice|Charlie|T04-A-to-C|1796902326056
  historyresult|Bob|Alice|T05-after-Charlie-left|1796902326072
  historyend

[Bob] 本次连接收到的全部报文：
  logok|Bob
  users|Bob:Bread,Alice:Apple
  groups|
  users|Bob:Bread,Alice:Apple,Charlie:Chocolate
  msg|Alice|T03-private-from-Alice
  users|Bob:Bread,Alice:Apple

断言合计：通过 25 项，未通过 0 项
```


### 重启后阶段（P2-T06）

```text
===== P2 协议级测试：重启后阶段（T06） =====
[PASS] P2-T06 重启后 Alice 仍可登录  (logok|Alice)
[PASS] P2-T06 重启后仍能查到消息 T03-private-from-Alice  (内容=[T03-private-from-Alice, T04-A-to-C, T04-B-to-A, T04-C-to-A, T05-after-Charlie-left])
[PASS] P2-T06 重启后仍能查到消息 T04-C-to-A  (内容=[T03-private-from-Alice, T04-A-to-C, T04-B-to-A, T04-C-to-A, T05-after-Charlie-left])
[PASS] P2-T06 重启后仍能查到消息 T04-A-to-C  (内容=[T03-private-from-Alice, T04-A-to-C, T04-B-to-A, T04-C-to-A, T05-after-Charlie-left])
[PASS] P2-T06 重启后仍能查到消息 T04-B-to-A  (内容=[T03-private-from-Alice, T04-A-to-C, T04-B-to-A, T04-C-to-A, T05-after-Charlie-left])
[PASS] P2-T06 重启后仍能查到消息 T05-after-Charlie-left  (内容=[T03-private-from-Alice, T04-A-to-C, T04-B-to-A, T04-C-to-A, T05-after-Charlie-left])
[PASS] P2-T06 重启后 Alice 的历史仍不含 Bob→Charlie （共 5 条）  (内容=[T03-private-from-Alice, T04-A-to-C, T04-B-to-A, T04-C-to-A, T05-after-Charlie-left])

[Alice] 本次连接收到的全部报文：
  logok|Alice
  users|Alice:Apple
  groups|
  historyresult|Alice|Bob|T03-private-from-Alice|1796902324852
  historyresult|Charlie|Alice|T04-C-to-A|1796902326056
  historyresult|Bob|Alice|T04-B-to-A|1796902326056
  historyresult|Alice|Charlie|T04-A-to-C|1796902326056
  historyresult|Bob|Alice|T05-after-Charlie-left|1796902326072
  historyend

断言合计：通过 7 项，未通过 0 项
```


### 服务器控制台

```text
【主阶段】
User Alice logged in successfully.
User Bob logged in successfully.
User Charlie logged in successfully.
Alice Sent message to Bob: T03-private-from-Alice
Bob Sent message to Charlie: T04-B-to-C
Charlie Sent message to Alice: T04-C-to-A
Bob Sent message to Alice: T04-B-to-A
User Charlie logged out.
Current online users: Bob, Alice
Bob Sent message to Alice: T05-after-Charlie-left
Alice Sent message to Charlie: T04-A-to-C
User Alice logged out.
Current online users: 
User Bob logged out.
Current online users: 
User Alice logged in successfully.
User Alice logged out.
Current online users: 
User Alice logged in successfully.
User Bob logged in successfully.
User Charlie logged in successfully.
User Charlie logged out.
Current online users: Bob, Alice
User Charlie logged in successfully.
User Charlie logged out.
Current online users: Bob, Alice
User Charlie logged in successfully.
User Charlie logged out.
Current online users: 
User Alice logged out.
Current online users: 
User Bob logged out.
Current online users:

【重启后阶段】
User Alice logged in successfully.
User Alice logged out.
Current online users: 
User Alice logged in successfully.
User Bob logged in successfully.
User Charlie logged in successfully.
User Charlie logged out.
Current online users: Bob, Alice
User Charlie logged in successfully.
User Charlie logged out.
Current online users: Bob, Alice
User Charlie logged in successfully.
User Charlie logged out.
Current online users: 
User Alice logged out.
Current online users: 
User Bob logged out.
Current online users:

【界面阶段】
User Alice logged in successfully.
User Charlie logged in successfully.
User Alice logged out.
Current online users: Charlie
User Charlie logged out.
Current online users: 
User Alice logged in successfully.
User Bob logged in successfully.
User Charlie logged in successfully.
Bob Sent message to Alice: T03-GUI-Bob-to-Alice
Bob Sent message to Alice: T08-second-message
Charlie Sent message to Bob: EXT04-unread-test
User Charlie logged out.
Current online users: Bob, Alice
User Charlie logged in successfully.
User Alice logged out.
Current online users: Bob, Charlie
User Bob logged out.
Current online users: 
User Charlie logged out.
Current online users:
```

