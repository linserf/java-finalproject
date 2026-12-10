# Java Lab2 FinalProject 提交说明

本目录包含 Project 1（航空订票系统）与 Project 2（多用户即时通信系统）的完整源码、VS Code 普通 Java 工程配置、本地依赖、数据库、运行说明、测试证据与两项目共用的实验报告。

- 实验报告：`REPORT.md`
- P1 源码：`Project1/src/`
- P2 源码：`Project2/src/`
- P2 本地依赖：`Project2/lib/sqlite-jdbc-3.55.0.0-windows+mac.jar`
- P2 数据库：`Project2/database/talk.db`
- 测试证据：`evidence/`（P1：`p1-t01.md`～`p1-t06.md`；P2：`p2-tests.md`、`p2-features.md`、`screenshots/`）

## 1. 开发与验收环境

| 项目 | 实际版本 / 配置 |
| --- | --- |
| IDE | Visual Studio Code |
| Java 扩展 | Language Support for Java™ by Red Hat（`redhat.java`）；Debugger for Java（`vscjava.vscode-java-debug`） |
| JDK | Azul Zulu 25 LTS FX 发行版：`Zulu25.38+201-CA`，`25.0.5.1+2-LTS`（2026-11-17），自带 JavaFX `25.0.5` |
| 工程类型 | VS Code 普通非托管 Java 工程（unmanaged folder），Standard 模式，直接从源码构建；未使用 Maven / Gradle |
| 数据库 | SQLite 3 文件型数据库（`Project2/database/talk.db`），通过 JDBC 直接访问 |
| JDBC 驱动 | Xerial `sqlite-jdbc-3.55.0.0-windows+mac.jar`（教师提供的小体积版本，约 3.8 MiB），**随包提交**于 `Project2/lib/` |
| 网络 | 仅本机 `localhost`，TCP 端口 `8888` |

`Project1`、`Project2` 是两个独立的普通 Java 工程，需分别作为文件夹在 VS Code 中打开。两工程的 `.vscode/settings.json` 均已配置源码路径、输出路径与本地依赖：

- `java.project.sourcePaths`：`src`
- `java.project.outputPath`：`bin`（编译产物，重新构建时生成，不随包提交）
- `java.project.referencedLibraries`：P1 为空；P2 为 `lib\sqlite-jdbc-3.55.0.0-windows+mac.jar`

`.vscode/launch.json` 提供一键启动配置，工作目录（`cwd`）固定为工程根目录，这样 P2 中的相对路径 `./database/talk.db` 才能正确解析。

## 2. Project 1：运行说明

### 2.1 构建与启动

1. 在 VS Code 中打开 `Project1` 目录（不要打开包含两个工程的外层目录）。
2. 确认 Java Runtime 为 Zulu 25 FX：命令面板执行 `Java: Configure Java Runtime`，核对项目 JDK。
3. 必要时执行 `Java: Clean Java Language Server Workspace` 后等待编译完成。
4. 启动：`F5` 选择「P1 航空订票（airline.App）」，或直接运行 `src/airline/App.java` 中的 `main`。

P1 为控制台程序，无外部依赖，不需要数据库和网络。

### 2.2 测试场景的切换方式

P1 的规模参数写在 `Project1/src/airline/App.java` 的 `main` 方法开头，通过三个常量控制：

```java
int PassengerNotCancel = 20;  // 只订票、不退票的乘客数
int PassengerCancel    = 5;   // 订票后再退票的乘客数
int TotalSeats         = 20;  // 航班总座位数
```

提交版本的默认值对应 `P1-T03` 场景。切换必做测试时按下表改这三个常量后重新运行：

| 测试 ID | `TotalSeats` | `PassengerNotCancel` | `PassengerCancel` | 乘客线程总数 |
| --- | ---: | ---: | ---: | ---: |
| P1-T01 | 20 | 10 | 0 | 10 |
| P1-T02 | 20 | 50 | 0 | 50 |
| P1-T03（提交默认） | 20 | 20 | 5 | 25 |

输出分三部分：每名乘客的 `booked` / `canceled` 结果行、`Flight.printStatistics()` 的累计计数、`Flight.print()` 的最终状态。程序在关键位置调用 `Flight.check()` 校验状态不变量，违反时直接抛 `IllegalStateException`。

### 2.3 选做测试（P1-T04 / T05 / T06）

测试代码在 `evidence/harness/p1/`（包 `airline.optest`），**不属于 Project1 的提交实现**，也不参与工程构建。

| 测试 | 测试类 | 结果文件 |
| --- | --- | --- |
| P1-T04 非法退票与重复退票 | `airline.optest.T04IllegalOps` | `evidence/p1-t04.md` |
| P1-T05 多次并发运行 | `airline.optest.T05Repeated` | `evidence/p1-t05.md` |
| P1-T06 同步 / 无同步受控对照 | `airline.optest.T06RaceCompare` | `evidence/p1-t06.md` |

编译与运行命令见 `evidence/harness/p1/README.md`。其中 `NoSyncFlight` 仅用于 P1-T06 对照实验，不是提交实现。

## 3. Project 2：运行说明

### 3.1 构建与启动

1. 在 VS Code 中打开 `Project2` 目录。
2. 确认 Java Runtime 为 Zulu 25 FX（`Java: Configure Java Runtime`）；`Project2/lib/sqlite-jdbc-3.55.0.0-windows+mac.jar` 应出现在 Java Projects 视图的 Referenced Libraries 中。
3. **先启动服务器**：`F5` 选择「P2 服务器（talk.server.Servers）」。服务器启动时自动建表并写入预置账号。
4. **再启动客户端**：`F5` 选择「P2 客户端（talk.client.Client）」。需要多个客户端时重复启动该配置（每个客户端是独立进程）。
5. 服务器是常驻进程，关闭其控制台即停止服务。

### 3.2 工作目录要求（重要）

`Db` 中的连接串是 `jdbc:sqlite:./database/talk.db`，相对**进程工作目录**。启动服务器时工作目录必须是 `Project2` 工程根目录，否则会连到别的路径。使用本目录提供的 `launch.json` 时该项由 `"cwd": "${workspaceFolder}"` 保证；命令行启动请自行切换工作目录：

```powershell
java -cp "bin;lib\sqlite-jdbc-3.55.0.0-windows+mac.jar" talk.server.Servers
```

### 3.3 测试账号与昵称

账号存放在 `user` 表，服务器启动时用 `INSERT OR IGNORE` 写入预置数据；昵称可在界面里改（写入 `user.nickname`）。

| 用户名 | 密码 | 预置昵称 |
| --- | --- | --- |
| `Alice` | `password1` | Apple |
| `Bob` | `password2` | Bread |
| `Charlie` | `password3` | Chocolate |

同一账号不允许重复登录；已登录时再次登录返回 `用户已登录，不能重复登录`。

### 3.4 数据库结构

`Db.init()` 在服务器启动时执行全部 `CREATE TABLE IF NOT EXISTS`，无需额外脚本：

| 表 | 字段 | 用途 |
| --- | --- | --- |
| `user` | `username`(PK), `password`, `nickname`, `lastlogintime` | 登录校验、昵称、上次登录时间（离线群消息补发依据） |
| `message` | `sender`, `receiver`, `content`, `id`, `time`, `delivered` | 私聊与群消息；`delivered=0` 表示离线未投递；群消息的 `receiver` 为 `GROUP:<id>` |
| `chatgroup` | `groupid`(PK), `groupname`, `admin` | 群基本信息 |
| `groupmember` | `groupid`, `member`（联合主键） | 群成员 |

随包提交的 `talk.db` 保留了实验数据：3 个账号、2 个群（`项目组`、`test`）、5 条消息，可直接作为初始化材料；如需从零开始，删除该文件后重启服务器即可（`database/` 目录必须存在）。

### 3.5 界面与功能

主界面为 800×600：顶部是「我：用户名」与三个按钮（历史记录、设置昵称、创建群聊）；左侧是**两个列表**——在线用户列表（显示 `昵称(账号)`）与会话列表（未读会话显示 `(n)`）；右侧是当前会话的消息区；底部是「新会话（账号）」输入框、消息输入框与「发送」按钮。

| 功能 | 操作方式 |
| --- | --- |
| 登录 | 登录窗口输入账号密码；失败时窗口内提示原因 |
| 在线用户 | 左侧第一个列表，随登录/退出实时更新，显示昵称并支持改昵称后刷新 |
| 私聊 | 点击在线用户（或会话列表项）建立会话，输入文字后点「发送」 |
| 对任意账号发起会话 | 在「新会话（账号）」填账号，再点「发送」：自动建会话并发送 |
| 群聊 | 「创建群聊」填写群名、Ctrl 多选成员；会话列表出现群后点击进入，发送即为群消息 |
| 未读提示 | 消息到达非当前会话时，会话列表显示 `(n)`；点击该会话后清零 |
| 历史记录 | 点击「历史记录」，把本人参与的私聊与群消息按会话归档显示（带时间） |
| 离线消息 | 给对方发消息时对方不在线，界面提示「离线，消息已保存」；对方下次登录自动收到 |
| 退出 | 关闭客户端窗口（发送 `bye` 后关闭连接） |

### 3.6 P2 测试的复现方式

| 部分 | 代码 | 复现方式 |
| --- | --- | --- |
| 协议级必做测试（T01～T05、T07 与 T06 重启后阶段） | `evidence/harness/p2/talk/p2test/` | 按 `evidence/harness/p2/README.md` 编译后运行 `talk.p2test.P2Scenario main` 与 `restart` |
| 扩展功能测试（EXT-01～EXT-03） | 同上 | 运行 `talk.p2test.P2Features` |
| 界面测试（T02、T03、T07、T08，EXT-01～EXT-04 的界面部分） | `evidence/harness/p2/gui.ps1` | 启动服务器后执行 `gui.ps1` 的 `launch / login / clickin / keys / shot` |

测试使用独立数据库（临时工作目录下的 `database/talk.db`），不会写入随包提交的 `Project2/database/talk.db`。

## 4. 通信端口与网络

- 服务器监听 `8888`，客户端固定连接 `localhost:8888`。
- 全部通信在本机 TCP 回环上完成，不需要外网，不依赖任何在线资源。

## 5. 已知边界与限制

以下为如实记录的实现边界，不影响 L1 必做功能的判定：

| 位置 | 限制 |
| --- | --- |
| 协议 | 一条消息占一行，字段之间用竖线分隔，`users` / `groups` 载荷内部再用逗号和冒号分隔。消息正文与昵称、群名中不能出现这些分隔字符；昵称与群名在服务端有校验，正文没有。 |
| 协议 | 空正文消息解码后字段不足，服务器返回 `chatfail`。 |
| 离线群消息 | 依赖 `user.lastlogintime`：首次登录（该值为 0）不补发历史群消息；上次登录之后才产生的群消息在下次登录时补发。 |
| 群管理 | 只实现建群与群内发消息，未实现退群、解散、加人/移人、群公告。 |
| 服务器 | 端口 `8888` 为编译期常量，未实现配置文件（P2-F08 未选做）。 |
| 客户端 | 接收线程在 `readLine()` 返回 `null`（服务器已断开）时会触发空指针异常，界面仍会进入「与服务器断开连接」的禁用状态。 |
| 历史查询 | 一次性返回全部参与的消息，无分页、关键词或时间过滤。 |
| 测试代码 | `evidence/harness/p1/`、`p2/` 不在工程的 `src` 内，VS Code 不会自动编译，需按各自的 `README.md` 手动 `javac`。 |

## 6. 目录结构

```text
Final-2025211675/
├── README.md                       本文件
├── REPORT.md                       两项目共用的实验报告
├── Project1/
│   ├── src/airline/App.java        入口：规模参数、线程创建与 join、最终统计
│   ├── src/airline/Flight.java     共享航班资源：订票/退票/状态校验
│   ├── src/airline/Passenger.java  乘客线程
│   └── .vscode/                    settings.json、launch.json
├── Project2/
│   ├── src/talk/common/Common.java     协议常量、编解码、Message 记录
│   ├── src/talk/server/Servers.java    入口、连接接受、ClientHandler 业务处理
│   ├── src/talk/server/Connect.java    单个连接的发送封装
│   ├── src/talk/db/Db.java             JDBC：用户/消息/群/离线消息
│   ├── src/talk/client/Client.java     JavaFX 客户端（登录/会话/群/昵称/历史）
│   ├── lib/sqlite-jdbc-3.55.0.0-windows+mac.jar   本地 JDBC 驱动（随包）
│   ├── lib/README.md                   依赖说明
│   ├── database/talk.db                SQLite 3 数据库文件（含实验数据）
│   └── .vscode/                        settings.json、launch.json
└── evidence/
    ├── p1-t01.md ～ p1-t06.md         P1 必做与选做测试证据
    ├── p2-tests.md                    P2 必做测试记录（T01～T08）
    ├── p2-features.md                 P2 扩展功能记录（EXT-01～EXT-04）
    ├── screenshots/                   P2 界面测试截图
    ├── raw/                           P1 测试的原始控制台输出
    └── harness/                       测试代码（p1/、p2/），不参与工程构建
```

## 7. 离线自测步骤

1. 解压本包到新目录，用 VS Code 分别打开 `Project1`、`Project2`。
2. 确认 JDK 为 Zulu 25 FX；`Project2` 的 Referenced Libraries 中有 `sqlite-jdbc-3.55.0.0-windows+mac.jar`。
3. 删除 `bin/`（若存在）后重新构建两个工程。
4. 运行 P1，按第 2.2 节切换 T01/T02/T03 三种参数，核对输出与 `evidence/` 中的记录一致；如需复核选做测试，按 `evidence/harness/p1/README.md` 编译并运行 P1-T04～T06。
5. 启动 P2 服务器，再启动三个客户端，用第 3.3 节账号登录；依次验证登录失败/成功、在线列表、私聊、群聊、历史查询，重启服务器后再次查询历史。
6. 如需复核 P2 测试，按 `evidence/harness/p2/README.md` 编译并运行协议级测试与界面脚本。
