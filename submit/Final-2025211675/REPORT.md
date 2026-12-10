# Java Lab2 实验报告

- 姓名：王鼎霖
- 学号：2025211675
- 开发环境：VS Code；Language Support for Java™ by Red Hat（`redhat.java`）+ Debugger for Java（`vscjava.vscode-java-debug`）；Azul Zulu 25 LTS FX（`Zulu25.38+201-CA`，Java `25.0.5.1`，自带 JavaFX `25.0.5`）；Xerial `sqlite-jdbc-3.55.0.0-windows+mac.jar`（教师提供的小体积版本，随包提交于 `Project2/lib/`）；SQLite 3 文件库 `Project2/database/talk.db`。两个工程均为 VS Code 普通非托管 Java 工程（Standard 模式），未使用 Maven / Gradle。构建、启动与测试账号见 `README.md`。

## 1. Project 1：航空订票系统

### 1.1 程序结构

三个类，职责划分如下：

| 文件 | 类 | 职责 |
| --- | --- | --- |
| `Project1/src/airline/App.java` | `App` | 入口。设定座位数、乘客数等规模参数；创建共享 `Flight`；创建并启动乘客线程；用 `join()` 等待全部线程结束；输出最终统计。 |
| `Project1/src/airline/Flight.java` | `Flight` | 共享资源。持有总座位数、可用座位集合、有效订单表与四类累计计数；提供 `book` / `cancel` / `check` / `print` / `printStatistics`。 |
| `Project1/src/airline/Passenger.java` | `Passenger` | 乘客线程体（`implements Runnable`）。每个实例代表一名乘客：执行一次订票，若被安排为退票乘客则再执行一次退票。 |

模块关系（文字示意）：

```text
App.main
  ├─ new Flight(TotalSeats)            ← 唯一的共享航班对象
  ├─ for (乘客 i) new Thread(new Passenger(flight, i, willCancel)).start()
  │        └─ Passenger.run() → flight.book(id) → flight.check()
  │                          → （退票乘客）flight.cancel(id)
  └─ for (每个线程) join(); flight.check();
     flight.printStatistics(); flight.print();
```

`Flight` 的状态由两部分组成，二者必须始终互补：`availableSeats`（`ArrayDeque<Integer>`，元素为座位号 1..C）与 `validOrders`（`Map<String,Integer>`，键为乘客标识、值为座位号）。航班的业务状态即由这两个集合的相对关系表达，而不是由单独的整数计数器表达；计数器只用于统计输出。

`App` 的启动顺序是：先启动全部「订票后取消」的乘客线程，再以约 10 ms 的间隔逐个启动只订票的乘客线程。这样退票发生在部分订票之间，能构造出「座位被释放后重新被利用」的交错。提交版本的默认规模为 20 座位、20 名只订票乘客、5 名订票后退票乘客（共 25 个乘客线程），对应 P1-T03 场景；P1-T01、P1-T02 通过修改 `App.main` 开头的三个常量切换，见 `README.md` 2.2 节。

### 1.2 多线程与同步机制

**线程。** 程序共有 1 + N 个线程：`main` 线程负责创建、启动、等待与收尾；N 个乘客线程都是通过 `new Thread(new Passenger(...))` 创建、由 `start()` 启动的普通线程，其 `run()` 由 JVM 在新线程中执行。乘客线程之间没有任何直接通信，全部交互都通过同一个 `Flight` 实例进行。

**共享资源。** 被多个线程同时访问的是同一个 `Flight` 实例上的：`availableSeats`、`validOrders`，以及 `successCount` / `bookFailCount` / `cancelCount` / `cancelFailCount` 四个累计计数器。其中前两者是业务状态，后四者只影响统计输出，但它们同样与状态变化绑定，必须在同一临界区内更新，否则统计与状态会出自不同时刻。

**锁对象与临界区。** 锁对象就是 `Flight` 实例本身：`book`、`cancel`、`check`、`print`、`printStatistics`、`getAvailableSeats` 均声明为 `synchronized` 实例方法，等价于以 `this` 为监视器。临界区就是这些方法的整个方法体。程序没有使用 `wait()` / `notify()`：本项目的操作都不需要「等待某个条件成立再继续」——余票不足、退票非法时直接失败返回，而不是等待其他线程退票，因此只需要互斥，不需要线程协作机制。

**检查与更新的原子性。** 关键在于「先判断、再修改」这一组动作必须整体处于同一临界区：

- `book(passengerId)`：先判 `availableSeats.isEmpty()`（余票不足）与 `validOrders.containsKey(passengerId)`（该乘客已有有效订单），两者均不成立才 `pollFirst()` 取座、`put()` 建订单、`successCount++`。若把判断与取座拆到两个临界区，两个线程可能同时通过 `isEmpty()` 判断，随后各取一次座位，出现负余票或超额订票；`containsKey` 判断与 `put` 同理，拆开就可能让同一乘客持有两个订单。
- `cancel(passengerId)`：以 `validOrders.containsKey(passengerId)` 作为唯一的合法性依据。不存在有效订单时（从未订票、已退过票、重复退票）直接返回 `false` 且不修改任何状态，只递增 `cancelFailCount`——非法或重复退票不会让 `availableSeats` 增加，这是 P1-F05 的实现位置。合法退票则 `remove` 订单、`offerLast` 归还座位号。

**状态不变量的校验。** `Flight.check()` 在锁内读取同一时刻的完整状态，检查三项：

1. `availableSeats.size() == totalSeats - validOrders.size()`，即 A + B = C；
2. `0 ≤ availableSeats.size() ≤ totalSeats`；
3. 有效订单占用的座位号集合与可用座位集合合并去重后，元素个数恰为 C。

第 3 项同时覆盖「同一座位被分配给两人」「座位号越界」「座位号凭空丢失」三种破坏。一旦违反任一项就抛出 `IllegalStateException`，程序立即中止，不会带着不一致的状态继续运行。`check()` 内部调用的 `getAvailableSeats()` 也是 `synchronized`，依靠 Java 内置锁的可重入性不会自锁死。

**线程结束与等待。** `App` 对每个乘客线程调用 `join()`，只有该线程结束后才继续；`join` 循环结束后再调用 `printStatistics()` 与 `print()`，二者同样是 `synchronized` 方法，因此最终统计读到的是一致且稳定（所有线程已结束）的状态，满足 P1-F07。

**关于 `Thread.sleep(10)` 与 `Thread.yield()`。** `App` 中逐个启动订票线程时的 10 ms 休眠、`Passenger` 退票前的 `yield()`，作用仅是让不同乘客的订票与退票在时间上更容易交错，从而更容易暴露竞态；它们是调整调度机会的手段，不是保证正确性的手段。正确性完全由上述临界区与不变量保证，与这两个调用是否存在无关。P1-T06 的对照实验给这一点提供了直接依据：在同一负载下仅删除 `synchronized`，三次运行分别有 6、5、5 轮违反状态不变量（见 1.3 节）。

### 1.3 测试与验证

三个必做测试均通过修改 `App.main` 开头的三个常量得到相应条件后运行 `airline.App`；控制台输出原文见 `evidence/` 目录下对应文件。

#### P1-T01：正常订票

- 测试条件：座位数 20；乘客线程 10（`PassengerNotCancel=10`、`PassengerCancel=0`）；全部只订票，不退票。
- 操作步骤：按上表修改常量后运行 `airline.App`，等待全部线程结束后读取 `printStatistics()` 与 `print()` 输出。
- 预期结果：10 次订票全部成功；无退票、无失败；最终有效订单 10、剩余座位 10，满足 A + B = C = 20，且 0 ≤ A ≤ C。

| 观察指标 | 实际值 |
| --- | --- |
| 初始总座位数 | 20 |
| 订票成功次数 | 10 |
| 订票失败次数 | 0 |
| 退票成功次数（如适用） | 0 |
| 最终有效订单数 | 10 |
| 最终剩余座位数 | 10 |

- 测试证据：`evidence/p1-t01.md`（10 行 `booked: true`，`Success count: 10`、`BookFail count: 0`、`Cancel count: 0`，最终 `Total seats: 20 / Available seats: 10 / Valid orders: 10`）。
- 结论：通过。10 + 10 = 20，A 在 [0, 20] 内，`Flight.check()` 在各线程结束点均未抛出异常。

#### P1-T02：座位竞争

- 测试条件：座位数 20；乘客线程 50（`PassengerNotCancel=50`、`PassengerCancel=0`）；全部只订票。
- 操作步骤：同上，乘客数改为 50 后运行。
- 预期结果：订票成功次数不超过 20，失败次数等于 50 减去成功次数；最终剩余座位 0、有效订单 20，不出现超额订票或负余票。

| 观察指标 | 实际值 |
| --- | --- |
| 初始总座位数 | 20 |
| 订票成功次数 | 20 |
| 订票失败次数 | 30 |
| 退票成功次数（如适用） | 0 |
| 最终有效订单数 | 20 |
| 最终剩余座位数 | 0 |

- 测试证据：`evidence/p1-t02.md`（50 行 `booked:` 结果，`Success count: 20`、`BookFail count: 30`、最终 `Available seats: 0 / Valid orders: 20`）。
- 结论：通过。成功 20 + 失败 30 = 50，成功次数恰等于座位数，未出现超额订票；A + B = 0 + 20 = 20。

#### P1-T03：订票与退票交错

- 测试条件：座位数 20；乘客线程 25（`PassengerNotCancel=20`、`PassengerCancel=5`）；5 名乘客先订票、`yield()` 后退票，其余 20 名乘客随后订票。
- 操作步骤：使用提交版本默认常量运行 `airline.App`。
- 预期结果：5 名退票乘客的订票与退票均成功，座位回到可用池；随后 20 名乘客的订票全部成功，即累计订票成功 25 次、退票成功 5 次；最终有效订单 20、剩余座位 0；`A + B = C`。

| 观察指标 | 实际值 |
| --- | --- |
| 初始总座位数 | 20 |
| 订票成功次数 | 25 |
| 订票失败次数 | 0 |
| 退票成功次数（如适用） | 5 |
| 最终有效订单数 | 20 |
| 最终剩余座位数 | 0 |

- 测试证据：`evidence/p1-t03.md`（乘客 0–4 各出现一行 `booked: true` 与一行 `canceled: true`，乘客 5–24 各一行 `booked: true`；`Success count: 25`、`Cancel count: 5`、`CancelFail count: 0`；最终 `Available seats: 0 / Valid orders: 20`）。
- 结论：通过。订票成功次数 25 是累计操作次数，与最终有效订单数 20 不相等属于正常现象：5 次退票释放的座位被后续乘客重新订走，最终仍是 20 个有效订单对应 20 个座位。累计 25 次成功订票恰好等于 25 名乘客各自成功订票一次，说明释放的座位确实被复用。

#### P1-T04：非法退票与重复退票

- 测试条件：单进程、单线程顺序调用，排除并发调度干扰；总座位数 20。场景 A（未售罄）：订票 → 退票 → 同一乘客重复退票 → 未订票乘客退票 → `book(null)`。场景 B（先售罄）：20 人订满 → 余票不足订票 → 售罄后未订票退票 → 合法退票 → 同一订单再次退票 → 用释放的座位重新订票。
- 操作步骤：运行 `airline.optest.T04IllegalOps`；程序在每次操作后读取 A、B 并调用 `check()`，逐项打印 `[PASS]`/`[FAIL]`。
- 预期结果：非法或重复操作返回 `false` 且不改变 A、B；合法操作正常改变状态；`check()` 始终通过。

| 观察指标 | 实际值 |
| --- | --- |
| 场景 A 非法操作次数 | 3（重复退票、未订票退票、`book(null)`） |
| 场景 A 非法操作前后 A / B | 均为 20 / 0 |
| 场景 B 售罄时未订票退票后 A / B | 0 / 20（余票未被凭空增加） |
| 场景 B 合法退票后再订票 | A：0 → 1 → 0，B：20 → 19 → 20 |
| 断言通过 / 未通过 | 22 / 0 |
| 累计计数（场景 A / 场景 B） | A：`Success=1, BookFail=1, CancelFail=2, Cancel=1`；B：`Success=21, BookFail=1, CancelFail=2, Cancel=1` |

- 测试证据：`evidence/p1-t04.md`（完整控制台输出与 22 条断言结果）。
- 结论：通过。非法操作只增加失败计数，不改变业务状态；合法退票释放的座位仍可被后续订票使用。

#### P1-T05：多次并发运行

- 测试条件：4 组输入条件各 20 轮，共 80 轮；并发驱动复现 `App` + `Passenger` 的启动顺序（先启动整组退票乘客，再按间隔逐个启动订票乘客，每次操作后调用 `check()`）。另外用提交版本入口 `airline.App` 原样连续运行 5 次。
- 操作步骤：运行 `airline.optest.T05Repeated`；再连续运行 `airline.App` 五次，读取最终统计。
- 每轮判定标准：`A + B = C`；`0 ≤ A ≤ C`；`B = 订票成功数 − 退票成功数`；`check()` 不抛异常。

| 输入条件 | 轮数 | 不变量违反 | 订票成功次数分布 | 最终 A / B |
| --- | ---: | ---: | --- | --- |
| A：20 座位、20 订票、5 退票、间隔 10ms | 20 | 0 | `{25=20}` | 0 / 20 |
| B：20 座位、10 订票、无退票、间隔 10ms | 20 | 0 | `{10=20}` | 10 / 10 |
| C：20 座位、50 订票、无退票、间隔 10ms | 20 | 0 | `{20=20}` | 0 / 20 |
| D：5 座位、100 订票、10 退票、无间隔 | 20 | 0 | `{11=1, 12=1, 13=4, 14=9, 15=5}` | 0 / 5 |

- `airline.App` 五次：`Success=25, BookFail=0, CancelFail=0, Cancel=5, Available=0, ValidOrders=20`，五次完全一致，输出无异常栈。
- 测试证据：`evidence/p1-t05.md`；完整 80 轮逐轮输出见 `evidence/raw/p1-t05.out`，`airline.App` 五次完整输出见 `evidence/raw/p1-t05-app-1.txt` ～ `p1-t05-app-5.txt`。
- 结论：通过。D 组的订票成功次数在 11～15 之间波动，退票次数随之在 6～10 间波动，这是线程交错顺序不同造成的合法差异；不论怎样交错，`A + B = 5` 与 `B = 成功数 − 退票数` 始终成立。

#### P1-T06：同步与移除同步保护的受控对照

- 测试条件：座位 100、只订票乘客 400、订票后退票乘客 20、启动间隔 0 ms；每版本 10 轮，单轮超时 8 s，独立运行 3 次。
- 对照实现：`Flight`（提交版本，全部方法 `synchronized`）与 `NoSyncFlight`（与 `Flight` 逐行相同，唯一区别是删除全部 `synchronized`）。两者由同一 `Driver` 驱动、负载参数完全一致。`NoSyncFlight` **仅用于本对照实验，不是提交实现**，也不参与 Project1 构建。
- 操作步骤：运行 `airline.optest.T06RaceCompare`；每个乘客订票或退票后立即调用 `check()`，全部线程结束后再判定 `A + B = C`。
- 预期结果：同步版本每轮满足不变量；无同步版本可能因竞态出现违反。

| 运行 | 实现 | 不变量违反轮数 | `check()` 失败次数 | 运行时异常 | 订票成功次数分布 |
| ---: | --- | ---: | ---: | ---: | --- |
| 1 | Flight（同步） | 0 / 10 | 0 | 0 | `{120=10}` |
| 1 | NoSyncFlight（仅对照） | 6 / 10 | 2330 | 17 | `{116=1, 118=2, 120=4, 121=2, 123=1}` |
| 2 | Flight（同步） | 0 / 10 | 0 | 0 | `{120=10}` |
| 2 | NoSyncFlight（仅对照） | 5 / 10 | 1978 | 13 | `{118=1, 120=7, 121=2}` |
| 3 | Flight（同步） | 0 / 10 | 0 | 0 | `{120=10}` |
| 3 | NoSyncFlight（仅对照） | 5 / 10 | 1874 | 19 | `{119=4, 120=5, 121=1}` |

- 无同步版本的违反形态：`A=0, B=96`（座位在并发修改中丢失）、`B=101`/`B=103`（超额订票）、`Invalid validOrdersSet.size()`（座位号被重复分配）；伴随 `ConcurrentModificationException` 与 `NullPointerException`。
- 测试证据：`evidence/p1-t06.md`；三次运行完整输出 `evidence/raw/p1-t06.out`、`p1-t06-run2.out`、`p1-t06-run3.out`。
- 结论：通过（对照达到目的）。同步版本 30 轮全部满足不变量；移除同步保护后，三次运行分别有 6、5、5 轮违反不变量。
- 验证局限：无同步版本也有 4～5 轮未出现最终校验错误，说明「多跑几次没出错」不能说明线程安全；同步版本的多轮通过同样不构成对所有线程调度下正确性的证明。正确性依据是 `book` / `cancel` 把检查与更新放在同一临界区，以及 `check()` 在锁内读取一致快照，而不是测试通过次数。

#### P1 测试汇总

| 测试 ID | 类型 | 结论 | 证据 |
| --- | --- | --- | --- |
| P1-T01 | 必做 | 通过 | `evidence/p1-t01.md` |
| P1-T02 | 必做 | 通过 | `evidence/p1-t02.md` |
| P1-T03 | 必做 | 通过 | `evidence/p1-t03.md` |
| P1-T04 | 选做 | 通过 | `evidence/p1-t04.md` |
| P1-T05 | 选做 | 通过 | `evidence/p1-t05.md` |
| P1-T06 | 选做 | 通过（对照达到目的） | `evidence/p1-t06.md` |

选做测试的代码位于 `evidence/harness/p1/`（包 `airline.optest`），不参与 Project1 的工程构建（`java.project.sourcePaths` 只包含 `src`），编译与运行命令见 `evidence/harness/p1/README.md`。`NoSyncFlight` 仅供 P1-T06 对照使用，不是提交实现，也不能作为正确实现。

## 2. Project 2：多用户即时通信系统

### 2.1 程序结构

四个包，客户端与服务器通过 `talk.common` 中的协议定义对接：

| 文件 | 类 / 记录 | 职责 |
| --- | --- | --- |
| `Project2/src/talk/common/Common.java` | `Common`、`Common.Message` | 协议常量（24 种消息类型、字段分隔符 `\|`、项分隔符 `,`、字段内分隔符 `:`）、`encode` / `decode`、消息记录（含 `delivered`）与群会话前缀 `GROUP:`。 |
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

**成帧方式。** 一条业务报文占一行，以 `\n` 结束；字段之间用 `|` 分隔，第一个字段是类型码，其后按固定顺序排列。列表型字段（在线用户、群列表、建群成员）在字段内部用 `,` 分隔，每一项再用 `:` 分隔键值。读写使用 `readLine()` / `write + newLine + flush`，因此**消息边界就是行边界**：一次 `readLine()` 恰好对应一条报文，TCP 的粘包与拆包由缓冲区按行组装解决，不需要长度前缀。代价是正文与名称里不能出现这三种分隔符。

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
| P2-T01 | P2-F01 | 错误密码、不存在用户、首条报文非 `login`、缺字段、正确信息、重复登录 | 四种非法路径与重复登录均返回 `logfail`（`用户名或密码错误` / `无效登录消息` / `用户已登录，不能重复登录`），正确信息返回 `logok\|Alice` | `evidence/p2-tests.md` P2-T01 | 通过 |
| P2-T02 | P2-F02、P2-F04 | 三个 JavaFX 客户端依次登录 | 在线列表依次为 `Alice:Apple` → `Bob:Bread,Alice:Apple` → `Bob:Bread,Alice:Apple,Charlie:Chocolate`，三端一致 | P2-T02；`screenshots/*-n04-online3.png` | 通过 |
| P2-T03 | P2-F03 | 协议级与界面级各发一条私聊；再发给不存在的用户 | 目标收到 `msg\|Alice\|…`，无关端 700 ms 内无线程报文；不存在的用户回 `chatfail\|接收者不存在` | P2-T03；`screenshots/Bob-n05-sent.png` 等 | 通过 |
| P2-T04 | P2-F03、P2-F04 | 三人交错互发 4 条 | 4 条均只到达目标端，无关端未收到 | P2-T04 | 通过 |
| P2-T05 | P2-F02、P2-F04 | Charlie 发 `bye`；另一次直接结束客户端进程 | 两端收到 `users\|Bob:Bread,Alice:Apple`；Bob→Alice 仍正常；日志 `User Charlie logged out.` | P2-T05；`screenshots/Alice-n10-offline-saved.png` | 通过 |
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

## 3. 功能、代码及验证证据映射

路径以提交包根目录（`Final-2025211675/`）为基准。P1 证据文件中的控制台输出对应 `Project1/src/` 下的实现；P2 的测试记录与截图见 2.4、2.5 节与 `evidence/p2-tests.md`、`evidence/p2-features.md`。

| 功能 ID | 完成状态 | 文件路径 | 类/方法 | 测试 ID | 证据位置 |
| --- | --- | --- | --- | --- | --- |
| P1-F01 | 已完成 | `Project1/src/airline/Flight.java` | `Flight(int totalSeats)` 构造器（初始化 1..C 的座位队列与空订单表） | P1-T01 | 1.3 节；`evidence/p1-t01.md` |
| P1-F02 | 已完成 | `Project1/src/airline/App.java`、`Project1/src/airline/Passenger.java` | `App.main`（创建/启动线程）、`Passenger.run` | P1-T01、P1-T02、P1-T03 | 1.3 节；`evidence/p1-t01.md` 等 |
| P1-F03 | 已完成 | `Project1/src/airline/Flight.java` | `book(String)`（余票判断与取座） | P1-T02、P1-T05 | 1.3 节；`evidence/p1-t02.md`、`evidence/p1-t05.md` |
| P1-F04 | 已完成 | `Project1/src/airline/Flight.java`、`Project1/src/airline/Passenger.java` | `cancel(String)`、`Passenger.run` 中的退票分支 | P1-T03、P1-T05 | 1.3 节；`evidence/p1-t03.md`、`evidence/p1-t05.md` |
| P1-F05 | 已完成 | `Project1/src/airline/Flight.java` | `book` 中的 `isEmpty` / `containsKey` 判断；`cancel` 中的 `containsKey` 判断 | P1-T02（余票不足）、P1-T04（非法与重复退票） | 1.3 节；`evidence/p1-t02.md`、`evidence/p1-t04.md` |
| P1-F06 | 已完成 | `Project1/src/airline/Flight.java` | 全部 `synchronized` 方法；`check()` 的不变量校验 | P1-T01～T06 | 1.2、1.3 节；`evidence/p1-t01.md`～`p1-t06.md` |
| P1-F07 | 已完成 | `Project1/src/airline/App.java`、`Project1/src/airline/Flight.java` | `App.main` 的 `join()` 循环；`printStatistics()`、`print()` | P1-T01～T03、P1-T05 | 1.3 节；三个证据文件的末尾统计块、`evidence/p1-t05.md` |
| P1-F08 | 已完成 | `Project1/src/airline/Flight.java` | `check()` 抛出的 `IllegalStateException` 断言 | P1-T01～T06 | 1.3 节；`evidence/p1-t01.md`～`p1-t06.md` |
| P2-F01 | 已完成 | `Project2/src/talk/server/Servers.java`、`Project2/src/talk/db/Db.java` | `ClientHandler.run` 登录段、`Db.verifyLogin`、`LOGOK` / `LOGFAIL` 分支 | P2-T01 | 2.4.1 节；`evidence/p2-tests.md` P2-T01 |
| P2-F02 | 已完成 | `Project2/src/talk/server/Servers.java` | `broadcastUsers(Map)`、`run` 的 `finally` 清理块 | P2-T02、P2-T05 | 2.4.1 节；`evidence/p2-tests.md` P2-T02、P2-T05；`evidence/screenshots/` |
| P2-F03 | 已完成 | `Project2/src/talk/server/Servers.java`、`Project2/src/talk/server/Connect.java` | `ClientHandler.run` 的 `CHAT` 分支、`writers.get(receiver)`、`Connect.send` | P2-T03、P2-T04 | 2.4.1 节；`evidence/p2-tests.md` P2-T03、P2-T04 |
| P2-F04 | 已完成 | `Project2/src/talk/server/Servers.java` | `main` 的 `accept()` 循环、`new ClientHandler(...).start()` | P2-T02、P2-T04 | 2.4.1 节；`evidence/p2-tests.md` P2-T02、P2-T04 |
| P2-F05 | 已完成 | `Project2/src/talk/db/Db.java`、`Project2/src/talk/server/Servers.java` | `Db.init()`、`Db.insert(...)`；`CHAT` 分支中的写入调用 | P2-T06 | 2.4.1 节；`evidence/p2-tests.md` P2-T06 |
| P2-F06 | 已完成 | `Project2/src/talk/db/Db.java`、`Project2/src/talk/server/Servers.java`、`Project2/src/talk/client/Client.java` | `Db.search(...)`；`HISTORY` 分支；`HistoryThread`、`ReceiveThread` 的 `HISTORYRESULT` / `HISTORYEND` 处理 | P2-T07 | 2.4.1 节；`evidence/p2-tests.md` P2-T07；`evidence/screenshots/Alice-n12-history.png` |
| P2-F07 | 已完成 | `Project2/src/talk/client/Client.java` | `LoginTask`、`ReceiveThread`、`SendMessageThread`、`Platform.runLater` 调用、`onDisconnected` | P2-T08 | 2.4.1 节；`evidence/p2-tests.md` P2-T08；`evidence/screenshots/Alice-n06-typing.png` 等 |
| P2-F08（选做） | 未选做 | — | — | — | — |
| EXT-01 | 已完成 | `Project2/src/talk/db/Db.java`、`Project2/src/talk/server/Servers.java`、`Project2/src/talk/client/Client.java` | `Db.verifyLogin` / `getNickname` / `updateNickname`；`SETNICK` 分支；`SetNicknameThread` | P2-T01、EXT-01 | `evidence/p2-features.md` EXT-01；`screenshots/Charlie-n13-nick-dialog.png` 等 |
| EXT-02 | 已完成 | `Project2/src/talk/db/Db.java`、`Project2/src/talk/server/Servers.java`、`Project2/src/talk/client/Client.java` | `Db.createGroup` / `groupsOf` / `membersOf` / `groupName`；`MAKEGROUP` / `GCHAT` 分支；`CreateGroupThread` | EXT-02 | `evidence/p2-features.md` EXT-02；`screenshots/Bob-n08-group-sent.png` 等 |
| EXT-03 | 已完成 | `Project2/src/talk/db/Db.java`、`Project2/src/talk/server/Servers.java` | `Db.insert(..., delivered)` / `fetchUndelivered` / `markDelivered` / `getMessagesAfter` / `updateLastLoginTime`；登录补投段 | EXT-03 | `evidence/p2-features.md` EXT-03；`screenshots/Charlie-n11-offline-received.png` 等 |
| EXT-04 | 已完成 | `Project2/src/talk/client/Client.java` | `chatMap` / `unreadMap` / `currentConv`、`ensureConversation`、两个 `ListCell` 渲染器、`chatList` 选中监听 | EXT-04 | `evidence/p2-features.md` EXT-04；`screenshots/Bob-n07-unread.png` |

## 4. AI 辅助开发说明

| 字段 | 实际内容 |
| --- | --- |
| 使用的 AI 工具 | AI 编码助手（Coding Agent）。工具与模型名称：DeepSeek Harness / `deepseek-flash` |
| 使用环节 | 用于设计讨论、生成候选代码与调试建议，以及报告与运行说明的整理；两个项目的程序结构、协议格式、同步方案和测试场景由本人确定并逐项修改。 |
| 对生成内容的主要修改或调整 | 按本人设计调整了类划分与职责（例如把协议常量与编解码集中到 `talk.common.Common`、把单连接写出封装为 `Connect`）；重写了 P1 中订票与退票的状态模型，改为「可用座位队列 + 有效订单表」并补充 `check()` 不变量校验；调整了 P2 服务器广播在线列表的加锁范围（在锁内取快照、锁外发送）；调整了 JavaFX 客户端的线程划分（登录用 `Task`、接收/发送/历史查询各用独立线程、界面更新统一走 `Platform.runLater`）。 |
| 验证方式及结果 | 在 VS Code + Zulu 25 FX 环境下从源码编译并运行两个项目。P1 按 P1-T01、P1-T02、P1-T03 三种参数各运行一次，核对 `booked` 结果、累计计数与最终状态，`check()` 未抛异常，输出见 `evidence/p1-t01.md` 至 `p1-t03.md`；另运行 P1-T04～T06 三个选做测试，结果见 1.3 节与 `evidence/p1-t04.md`～`p1-t06.md`。P2 启动真实服务器与三个 JavaFX 客户端完成 P2-T01～T08 与 EXT-01～EXT-04：协议级断言 50 项（32 项必做 + 18 项扩展）全部通过，界面行为以 15 张截图记录，并在重启服务器后复查历史记录，结果见 2.4 节、2.5 节与 `evidence/p2-tests.md`、`evidence/p2-features.md`。 |
