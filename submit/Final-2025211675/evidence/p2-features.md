# P2 扩展功能测试记录（EXT-01～EXT-04）

本文件记录 Project 2 选做扩展的实际验证：JDBC 用户信息与昵称、群聊、离线消息、未读提示与会话切换。协议级部分由 `talk.p2test.P2Features` 自动断言，界面部分用真实客户端截图。

## EXT-01：用 JDBC 保存和管理用户信息、昵称

- 实现：`user(username, password, nickname, lastlogintime)` 表；`Db.verifyLogin` 校验登录，`Db.getNickname` / `Db.updateNickname` 读写昵称，`NICKOK` / `NICKFAIL` 返回结果，改昵称后服务器重新广播在线列表。
- 操作步骤：Alice 把昵称改成 `AliceNew`；再试空昵称、超长昵称；最后改回 `Apple`；界面中用「设置昵称」对话框把 Charlie 改成 `Choco2`。

| 场景 | 实际结果 | 结论 |
| --- | --- | --- |
| 修改昵称 | `nickok\|AliceNew`，Bob 收到 `users\|Bob:Bread,Alice:AliceNew,Charlie:Chocolate` | 通过 |
| 空昵称 | `nickfail\|昵称不能为空` | 通过 |
| 超过 16 字符 | `nickfail\|昵称包含非法字符或长度超过16个字符` | 通过 |
| 改回 | `nickok\|Apple` | 通过 |
| 界面级 | 昵称对话框确认后，Alice 在线列表实时变为 `Choco2(Charlie)` | 通过 |

![修改昵称对话框](screenshots/Charlie-n13-nick-dialog.png)

![昵称变更实时广播到其他客户端](screenshots/Alice-n14-nick-broadcast.png)

- 结论：通过。昵称持久化在 `user` 表中，登录时随 `users` 广播带给所有客户端。

## EXT-02：群聊

- 实现：`chatgroup(groupid, groupname, admin)` + `groupmember(groupid, member)` 两张表；`makegroup` 建群（建群者是群主且必须在成员列表里），`groups` 下发本人所在群，`gchat` / `gmsg` 收发群消息，群消息以 `receiver = "GROUP:<id>"` 存进 `message` 表。
- 操作步骤：Alice 建群 `TestGroup`，成员 Alice、Bob、Charlie；Bob 在群里发消息；Bob 向不存在的群发消息；界面中 Bob 在 TestGroup 会话里发送 `EXT02-GUI-group-hello`。

| 场景 | 实际结果 | 结论 |
| --- | --- | --- |
| 建群 | `groupok\|1\|TestGroup` | 通过 |
| 群列表 | Bob、Charlie 均收到 `groups\|1:TestGroup` | 通过 |
| 群消息路由 | Alice、Charlie 收到 `gmsg\|1\|Bob\|EXT02-B-to-group`；发送者本人不收到自己的群消息 | 通过 |
| 非成员/不存在群 | `gchatfail\|您不是群成员或群不存在` | 通过 |
| 界面级 | Bob 界面显示 `我：EXT02-GUI-group-hello`，Alice 的 TestGroup 会话显示 `群消息：Bread(Bob):EXT02-GUI-group-hello` | 通过 |

![Bob 在群里发消息](screenshots/Bob-n08-group-sent.png)

![Alice 收到群消息](screenshots/Alice-n09-group-content.png)

- 结论：通过。

## EXT-03：离线消息保存与上线后获取

- 实现：私聊时若接收者不在线，`Db.insert(..., delivered=0)` 落库并回 `chatoffline`；登录时 `Db.fetchUndelivered` 取出并逐条 `offmsg` 下发，随后 `Db.markDelivered` 置 1，保证只投递一次。群消息以 `receiver = "GROUP:<id>"` 落库，登录时 `Db.getMessagesAfter(username, lastlogintime)` 取上次登录之后的群消息，用 `goff` 补发。
- 操作步骤：Charlie 下线；Alice 给 Charlie 发私聊并往群里发一条；Charlie 重新登录；再退出登录一次，确认不重复投递。

| 场景 | 实际结果 | 结论 |
| --- | --- | --- |
| 给离线用户发私聊 | Alice 收到 `chatoffline\|Charlie`，消息以 `delivered=0` 落库 | 通过 |
| 离线群消息 | 库中出现 `receiver=GROUP:1` 的记录，在线成员 Bob 照常收到 `gmsg` | 通过 |
| 重新登录 | Charlie 收到 `offmsg\|Alice\|EXT03-offline-private\|...` 与 `goff\|1\|Alice\|EXT03-offline-group\|...` | 通过 |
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

| username | 昵称 nickname | 上次登录 lastlogintime |
| --- | --- | ---: |
| Alice | Apple | 1796902602188 |
| Bob | Bread | 1796902602203 |
| Charlie | Choco2 | 1796902602207 |

群表（`chatgroup` / `groupmember`）：

| groupid | 群名 | 群主 admin | 成员 |
| ---: | --- | --- | --- |
| 1 | TestGroup | Alice | Alice,Bob,Charlie |

消息表（`message`，`delivered=0` 表示离线未投递）：

| id | sender | receiver | content | time | delivered |
| ---: | --- | --- | --- | --- | ---: |
| 1 | Alice | Bob | T03-private-from-Alice | 19:32:04 | 1 |
| 2 | Bob | Charlie | T04-B-to-C | 19:32:05 | 1 |
| 3 | Charlie | Alice | T04-C-to-A | 19:32:06 | 1 |
| 4 | Bob | Alice | T04-B-to-A | 19:32:06 | 1 |
| 5 | Bob | Alice | T05-after-Charlie-left | 19:32:06 | 1 |
| 6 | Alice | Charlie | T04-A-to-C | 19:32:06 | 1 |
| 7 | Bob | GROUP:1 | EXT02-B-to-group | 19:32:08 | 1 |
| 8 | Alice | Charlie | EXT03-offline-private | 19:32:08 | 1 |
| 9 | Alice | GROUP:1 | EXT03-offline-group | 19:32:08 | 1 |
| 10 | Bob | Alice | T03-GUI-Bob-to-Alice | 19:34:12 | 1 |
| 11 | Bob | Alice | T08-second-message | 19:34:35 | 1 |
| 12 | Charlie | Bob | EXT04-unread-test | 19:34:53 | 1 |
| 13 | Bob | GROUP:1 | EXT02-GUI-group-hello | 19:35:05 | 1 |
| 14 | Alice | Charlie | EXT03-GUI-offline | 19:35:38 | 1 |

## 附录：扩展功能协议级输出

```text
===== P2 扩展功能协议级测试：EXT-01 昵称 / EXT-02 群聊 / EXT-03 离线消息 =====

--- EXT-01 昵称（JDBC user 表） ---
[PASS] EXT-01 修改昵称成功，返回 nickok  (nickok|AliceNew)
[PASS] EXT-01 昵称变更广播给其他客户端（Alice:AliceNew）  (users={Bob=Bread, Alice=AliceNew, Charlie=Chocolate})
[PASS] EXT-01 空昵称被拒绝  (nickfail|昵称不能为空)
[PASS] EXT-01 超过 16 个字符的昵称被拒绝  (nickfail|昵称包含非法字符或长度超过16个字符)
[PASS] EXT-01 昵称可改回  (nickok|Apple)

--- EXT-02 群聊（chatgroup / groupmember 表） ---
[PASS] EXT-02 建群成功，返回 groupok|id|群名  (groupok|1|TestGroup)
[PASS] EXT-02 群成员收到群列表，含新群  (groups|1:TestGroup)
[PASS] EXT-02 Charlie 也收到群列表  (groups|1:TestGroup)
[PASS] EXT-02 群消息送达群成员 Alice  (gmsg|1|Bob|EXT02-B-to-group)
[PASS] EXT-02 群消息送达群成员 Charlie  (gmsg|1|Bob|EXT02-B-to-group)
[PASS] EXT-02 发送者本人不会收到自己发的群消息  (（超时未收到）)
[PASS] EXT-02 向不存在的群发消息返回 gchatfail  (gchatfail|您不是群成员或群不存在)

--- EXT-03 离线消息（message.delivered / user.lastlogintime） ---
[PASS] EXT-03 给离线用户发私聊，服务器返回 chatoffline 并落库  (chatoffline|Charlie)
[PASS] EXT-03 群里其他在线成员仍能收到群消息  (gmsg|1|Alice|EXT03-offline-group)
[PASS] EXT-03 重新登录后收到离线私聊（offmsg）  (offmsg|Alice|EXT03-offline-private|1796902328684)
[PASS] EXT-03 重新登录后收到离线群消息（goff）  (goff|1|Alice|EXT03-offline-group|1796902328688)
[PASS] EXT-03 离线私聊只投递一次，再次登录不重复收到  (（超时未收到）)

--- 群消息进入历史记录 ---
[PASS] EXT-02/EXT-03 历史记录包含群消息  (条数=8，内容=[EXT02-B-to-group, EXT03-offline-group, EXT03-offline-private, T03-private-from-Alice, T04-A-to-C, T04-B-to-A, T04-C-to-A, T05-after-Charlie-left])

断言合计：通过 18 项，未通过 0 项
```


