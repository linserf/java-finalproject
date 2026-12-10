# P2 测试代码（P2-T01～T08、EXT-01～EXT-04）

产生 `evidence/p2-tests.md`、`evidence/p2-features.md` 与 `evidence/screenshots/` 中结果的测试代码。它们**不是 Project2 的提交实现**，也不参与工程构建。

## 文件

| 文件 | 作用 |
| --- | --- |
| `talk/p2test/ProtocolClient.java` | 协议级测试客户端：按 `talk.common.Common` 的行协议收发，支持「等待指定类型报文」「在时间窗内确认没有收到某类报文」「收满一次历史查询结果」 |
| `talk/p2test/Checks.java` | 解析 `users`（`user:nick`）等载荷的小工具 |
| `talk/p2test/P2Scenario.java` | 必做测试：`main` 覆盖 T01～T05、T07；`restart` 在服务器重启后覆盖 T06 |
| `talk/p2test/P2Features.java` | 扩展功能：EXT-01 昵称、EXT-02 群聊、EXT-03 离线消息 |
| `gui.ps1` | 界面驱动脚本：启动真实 JavaFX 客户端、点击控件、键入文字、截图 |

## 一、协议级测试

在包根目录编译（驱动 JAR 已随包提供）：

```powershell
javac -encoding UTF-8 -cp "Project2/lib/sqlite-jdbc-3.55.0.0-windows+mac.jar" -d evidence/harness/bin (Get-ChildItem Project2/src -Recurse -Filter *.java).FullName + (Get-ChildItem evidence/harness/p2/talk/p2test -Filter *.java).FullName
```

准备**独立的工作目录**（不写入随包的 `Project2/database/talk.db`），启动服务器：

```powershell
$cp = "$PWD/evidence/harness/bin;$PWD/Project2/lib/sqlite-jdbc-3.55.0.0-windows+mac.jar"
New-Item -ItemType Directory -Force 'p2test-run/database' | Out-Null
Start-Process java -ArgumentList @('-cp', $cp, 'talk.server.Servers') -WorkingDirectory "$PWD/p2test-run"
```

依次执行三个阶段：

```powershell
java -cp $cp talk.p2test.P2Scenario main      # T01～T05、T07
# 停止服务器进程，用同一工作目录重启后再执行：
java -cp $cp talk.p2test.P2Scenario restart   # T06
java -cp $cp talk.p2test.P2Features           # EXT-01～EXT-03
```

全部通过时退出码为 0，有失败项时打印 `[FAIL]` 行并返回 1。三个阶段的控制台输出就是两份证据文件附录中的原文。

## 二、界面测试

`gui.ps1` 用 Win32 调用驱动真实客户端窗口：`SetProcessDpiAwarenessContext` 保证坐标与截图按物理像素一致，`AttachThreadInput` + `SetForegroundWindow` 保证目标窗口置前，鼠标点击激活窗口并聚焦控件，`SendKeys` 键入。主界面为 800×600（150% 缩放下窗口约 1222×956），三个窗口会互相覆盖，脚本在登录/截图前会先把目标窗口移到屏幕左上角。

```powershell
# 服务器需先启动（见上一步）
pwsh -File evidence/harness/p2/gui.ps1 -Action launch            # 启动 Alice/Bob/Charlie
pwsh -File evidence/harness/p2/gui.ps1 -Action login  -Target Alice
pwsh -File evidence/harness/p2/gui.ps1 -Action clickin -Target Alice -X 80 -Y 98    # 选中在线用户
pwsh -File evidence/harness/p2/gui.ps1 -Action keys   -Target Alice -Text 'hello'
pwsh -File evidence/harness/p2/gui.ps1 -Action shot   -Target Alice -Text 'mine'
```

| 动作 | 参数 | 说明 |
| --- | --- | --- |
| `launch` | — | 用 `javaw` 启动三个客户端，PID 写入 `raw/gui/pids.json` |
| `launchone` | `-Target` | 只启动一个客户端并登记 PID（测试重连/离线投递时用） |
| `login` | `-Target` | 移动窗口后依次点击用户名框、密码框、登录按钮并键入账号 |
| `shot` | `-Target`、`-Text` | 置前后截图到 `raw/gui/` |
| `clickin` | `-Target`、`-X`、`-Y` | 在窗口内相对坐标处点击 |
| `keys` | `-Target`、`-Text` | 向窗口发送按键（支持 `{TAB}`、`^a` 等 SendKeys 语法） |
| `move` / `resize` | `-Target`、`-X/-Y` 或 `-W/-H` | 移动 / 调整窗口 |
| `stop` | — | 结束所有客户端进程 |

- 坐标按 800×600 主界面、150% 缩放实测；换分辨率或缩放比例需要按截图重新校准。
- `raw/gui/` 是脚本输出目录；`evidence/screenshots/` 只保留报告中引用的截图。
