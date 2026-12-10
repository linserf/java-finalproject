# -*- coding: utf-8 -*-
"""更新 README.md 与 REPORT.md 中与测试代码路径、P2 测试相关的说明。"""
import pathlib

readme = pathlib.Path("Final-学号/README.md")
t = readme.read_text(encoding="utf-8")

pairs = [
    (
        "三个选做测试的代码放在 `evidence/harness/`（包 `airline.optest`），**不属于 Project1 的提交实现**，也不参与工程构建（`java.project.sourcePaths` 只包含 `src`）。",
        "三个选做测试的代码放在 `evidence/harness/p1/`（包 `airline.optest`），**不属于 Project1 的提交实现**，也不参与工程构建（`java.project.sourcePaths` 只包含 `src`）。",
    ),
    (
        "编译与运行命令见 `evidence/harness/README.md`，需在本包根目录执行。完整原始控制台输出在 `evidence/raw/`。",
        "编译与运行命令见 `evidence/harness/p1/README.md`，需在本包根目录执行。完整原始控制台输出在 `evidence/raw/`。",
    ),
    (
        "| 测试代码 | `evidence/harness/` 不在 `Project1/src` 内，VS Code 工程不会自动编译它，需按 `evidence/harness/README.md` 手动 `javac`。 |",
        "| 测试代码 | `evidence/harness/p1/`、`p2/` 不在工程的 `src` 内，VS Code 不会自动编译，需按各自的 `README.md` 手动 `javac`。 |",
    ),
    (
        """└── evidence/
    ├── p1-t01.md / p1-t02.md / p1-t03.md   P1-T01～T03 的必做测试证据
    ├── p1-t04.md / p1-t05.md / p1-t06.md   P1-T04～T06 的选做测试证据
    ├── raw/                                上述测试的原始控制台输出
    └── harness/                            选做测试代码（不参与 Project1 构建）
```""",
        """└── evidence/
    ├── p1-t01.md / p1-t02.md / p1-t03.md   P1-T01～T03 的必做测试证据
    ├── p1-t04.md / p1-t05.md / p1-t06.md   P1-T04～T06 的选做测试证据
    ├── p2-tests.md                         P2-T01～T08 的测试记录（含原始输出）
    ├── screenshots/                        P2 界面测试截图
    ├── raw/                                P1 测试的原始控制台输出
    └── harness/                            测试代码（p1/、p2/），不参与工程构建
```""",
    ),
]
for old, new in pairs:
    if old not in t:
        raise SystemExit("README NOT FOUND: " + old[:60])
    t = t.replace(old, new)

# 在 3.4 数据库初始化之后插入 3.5 测试复现小节
anchor = "## 4. 通信端口与网络"
section = """### 3.5 P2 测试的复现方式

P2 的必做测试记录见 `evidence/p2-tests.md`，其中包含协议级断言的完整输出、服务器控制台日志与界面截图索引。测试分三部分：

| 部分 | 代码 | 复现方式 |
| --- | --- | --- |
| 协议级测试（T01～T05、T07，以及 T06 的重启后阶段） | `evidence/harness/p2/talk/p2test/` | 按 `evidence/harness/p2/README.md` 编译后运行 `talk.p2test.P2Scenario main` 与 `restart` |
| 界面测试（T02、T03、T05、T07、T08 的界面部分） | `evidence/harness/p2/gui.ps1` | 启动服务器后执行 `gui.ps1 -Action launch / login / shot / clickin / keys` |
| 重启持久化（T06） | 同一协议级测试的两个阶段 | 第一次运行结束后重启服务器进程，再运行 `restart` 阶段 |

测试使用独立数据库（工作目录 `p2test-run/` 下的 `database/talk.db`），不会写入随包提交的 `Project2/database/talk.db`。

"""
if anchor not in t:
    raise SystemExit("anchor not found")
t = t.replace(anchor, section + anchor)
readme.write_text(t, encoding="utf-8", newline="\n")
print("README.md updated")

report = pathlib.Path("Final-学号/REPORT.md")
r = report.read_text(encoding="utf-8")
old = "选做测试的代码位于 `evidence/harness/`（包 `airline.optest`），不参与 Project1 的工程构建（`java.project.sourcePaths` 只包含 `src`），编译与运行命令见 `evidence/harness/README.md`。"
new = "选做测试的代码位于 `evidence/harness/p1/`（包 `airline.optest`），不参与 Project1 的工程构建（`java.project.sourcePaths` 只包含 `src`），编译与运行命令见 `evidence/harness/p1/README.md`。"
if old not in r:
    raise SystemExit("REPORT harness sentence not found")
r = r.replace(old, new)
report.write_text(r, encoding="utf-8", newline="\n")
print("REPORT.md updated")
