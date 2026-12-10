# -*- coding: utf-8 -*-
"""把选做测试的原始控制台输出组合成 evidence/*.md，原文一律从 raw 文件读取，不手工转录。"""
import pathlib
import re

BASE = pathlib.Path("project1/evidence")
RAW = BASE / "raw"


def read(name):
    return (RAW / name).read_text(encoding="utf-8").rstrip()


def fence(text):
    return "```text\n" + text + "\n```\n"


def write_md(name, header, blocks, footer):
    parts = [header.rstrip(), ""]
    parts.extend(blocks)
    parts.append(footer.rstrip())
    (BASE / name).write_text("\n".join(parts) + "\n", encoding="utf-8", newline="\n")
    print("written", name, len("\n".join(parts)), "chars")


# ---------------- P1-T04 ----------------
t04_raw = read("p1-t04.out")
assert "断言合计：通过 22 项，未通过 0 项" in t04_raw
t04_header = """# P1-T04 未订票退票与重复退票

- 测试条件：单进程、单线程顺序调用，排除并发调度干扰；被测对象为提交版本的 `airline.Flight`，总座位数 20。
  - 场景 A（未售罄）：订票 → 首次退票 → **同一乘客重复退票** → **未订票乘客退票** → **以 null 订票**。
  - 场景 B（先售罄）：20 人订满 → 余票不足订票 → **售罄后未订票退票** → 合法退票 → **同一订单再次退票** → 用释放的座位重新订票。
- 操作步骤：编译 `Project1/src/airline` 与测试类后运行 `airline.optest.T04IllegalOps`。程序在每次操作后读取 A（剩余座位）、B（有效订单），并调用 `Flight.check()` 校验不变量，逐项打印 `[PASS]`/`[FAIL]`。
- 预期结果：全部非法或重复操作返回 `false` 且不改变 A、B；合法操作正常改变状态；`check()` 始终通过。
- 运行环境：Windows，Zulu 25.0.5.1（`25.0.5.1+2-LTS`），Java 25。

## 控制台输出（原文）
"""
t04_footer = """## 结论

通过。22 项断言全部符合预期：

- 重复退票、未订票退票、`book(null)` 均返回 `false`，操作前后 A、B 完全不变（A=20、B=0；售罄场景为 A=0、B=20）；
- 售罄时非法退票不会让余票从 0 变成 1，即非法操作不能凭空释放座位；
- 合法退票释放的座位可以被后续乘客重新订到（A 由 1 变回 0，B 由 19 回到 20），说明「拒绝非法操作」没有破坏合法路径；
- 累计计数与预期一致：场景 A 为 `Success=1, BookFail=1, CancelFail=2, Cancel=1`，场景 B 为 `Success=21, BookFail=1, CancelFail=2, Cancel=1`，即非法操作只增加失败计数，不改变业务状态。

对应实现是 `Flight.cancel()` 中以 `validOrders.containsKey(passengerId)` 作为唯一合法性依据：订单不存在时直接返回 `false`，不触碰 `availableSeats` 与 `validOrders`。
"""
write_md("p1-t04.md", t04_header, [fence(t04_raw)], t04_footer)

# ---------------- P1-T05 ----------------
t05_raw = read("p1-t05.out")
app_summary = read("p1-t05-app-summary.txt")
summary_lines = [
    line
    for line in t05_raw.splitlines()
    if line.startswith(("A：T03", "B：T01", "C：T02", "D：高竞争")) or line.startswith("结论：")
]
# 每组汇总行在正文与末尾汇总中各出现一次，按原顺序去重
deduped = list(dict.fromkeys(summary_lines))
assert len(deduped) == 5, deduped
summary_lines = deduped
t05_header = """# P1-T05 相同与不同输入条件下的多次并发运行

- 测试条件：被测对象为提交版本 `airline.Flight`；并发驱动复现 `App` + `Passenger` 的启动顺序——先启动整组退票乘客，再按间隔逐个启动只订票乘客，每个乘客订票后调用 `check()`，退票乘客 `yield()` 后执行退票并再次 `check()`。共 4 组输入条件，每组各 20 轮，共 80 轮。
- 操作步骤：
  1. 运行 `airline.optest.T05Repeated`，逐轮打印状态并判定不变量；
  2. 另外用提交版本入口 `airline.App` 原样连续运行 5 次，只读最终统计。
- 每轮判定标准：`A + B = C`；`0 ≤ A ≤ C`；`B = 订票成功数 − 退票成功数`；`check()` 不抛异常。
- 运行环境：Windows，Zulu 25.0.5.1（`25.0.5.1+2-LTS`），Java 25；整轮总耗时约 17.6 s。

## 四组输入条件的汇总（原文）
"""
t05_blocks = [fence("\n".join(summary_lines)), "", "## 提交版本入口 `airline.App` 连续运行 5 次（原文）", "",
              fence(app_summary), "",
              "## 观察", ""]
t05_footer = """- 四组输入条件共 80 轮，`不变量违反 0 轮`、`check 失败 0 次`、`运行时异常 0 次`，每轮均满足 A + B = C 与 0 ≤ A ≤ C。
- A 组（T03 等价配置）20 轮全部是 `成功=25、退票=5、余票=0、订单=20`；B 组全部 `成功=10`；C 组全部 `成功=20`。三组结果稳定，与 P1-T01～T03 的必做测试一致。
- D 组（5 座位、100 名订票乘客、10 名退票乘客、无启动间隔）的订票成功次数在 11～15 之间波动（分布 `{11=1, 12=1, 13=4, 14=9, 15=5}`），退票成功次数随之在 6～10 之间波动。这是线程交错顺序不同导致的**合法**差异：谁先抢到座位、谁先退票并不固定；不论怎样交错，`A + B = 5` 恒成立、`B = 成功数 − 退票数` 恒成立，因此状态始终一致。这一组正是「不同线程执行顺序下状态仍然正确」的直接证据。
- `airline.App` 原样运行 5 次，最终统计完全一致（`Success=25, BookFail=0, CancelFail=0, Cancel=5, Available=0, ValidOrders=20`），且输出中没有异常栈。

## 完整逐轮输出

完整 80 轮输出见 `evidence/raw/p1-t05.out`（本文件已节选汇总，逐轮明细未手工转录，避免抄写误差）；`airline.App` 五次的完整输出见 `evidence/raw/p1-t05-app-1.txt` ～ `p1-t05-app-5.txt`。

## 结论

通过。四组输入条件下各 20 轮并发运行均满足状态不变量，且不同交错顺序只影响订票成功次数，不影响状态一致性。
"""
write_md("p1-t05.md", t05_header, t05_blocks, t05_footer)

# ---------------- P1-T06 ----------------
row_re = re.compile(r"(\d+)\s+(\d+)\s+(\d+)\s+(\d+)\s+(\d+)\s+(\{[^}]*\})")
runs = []
for i, fname in enumerate(["p1-t06.out", "p1-t06-run2.out", "p1-t06-run3.out"], start=1):
    text = read(fname)
    sync_row = [ln for ln in text.splitlines() if ln.startswith("Flight（提交版本")][0]
    nosync_row = [ln for ln in text.splitlines() if ln.startswith("NoSyncFlight（已移除")][0]
    detail = [ln for ln in text.splitlines() if ln.startswith("无同步版本异常明细")][0]
    runs.append((i, row_re.search(sync_row).groups(), row_re.search(nosync_row).groups(), detail))

table = ["| 运行 | 实现 | 轮数 | 不变量违反轮数 | 超时 | check() 失败次数 | 运行时异常次数 | 订票成功次数分布 |",
         "| ---: | --- | ---: | ---: | ---: | ---: | ---: | --- |"]
for i, s, n, _ in runs:
    table.append("| %d | Flight（synchronized） | %s | %s | %s | %s | %s | `%s` |" % (i, s[0], s[1], s[2], s[3], s[4], s[5]))
    table.append("| %d | NoSyncFlight（仅对照） | %s | %s | %s | %s | %s | `%s` |" % (i, n[0], n[1], n[2], n[3], n[4], n[5]))

details = "\n".join("- 第 %d 次：%s" % (i, d) for i, _, _, d in runs)
t06_raw = read("p1-t06.out")

t06_header = """# P1-T06 同步与移除同步保护的受控对照实验

- 测试条件：座位 100、只订票乘客 400、订票后退票乘客 20、启动间隔 0 ms；每个版本 10 轮，单轮超时 8 s，共独立运行 3 次。
- 对照实现：
  - `Flight`：提交版本，`book` / `cancel` / `check` 等方法均为 `synchronized`；
  - `NoSyncFlight`：**仅用于本对照实验**，与 `Flight` 逐行相同，唯一区别是删除全部 `synchronized` 修饰符。它不参与 Project1 的构建，也不是提交实现。
- 操作步骤：两者由同一个 `Driver` 驱动、负载参数完全相同（同一份代码路径、同样的线程数与启动顺序），每个乘客订票或退票后立即调用 `check()` 校验不变量；全部乘客线程结束后再读取 A、B 并做最终校验。
- 判定标准：全部线程结束后 `A + B = C` 且 `check()` 不抛异常，记为「不变量通过」；否则记为「不变量违反」并打印原因。
- 运行环境：Windows，Zulu 25.0.5.1（`25.0.5.1+2-LTS`），Java 25，单次对照运行约 0.6 s。

## 三次独立运行的对照结果

"""
t06_mid = ["\n".join(table), "", "异常明细（无同步版本）：", "", details, "",
           "## 第一次运行的完整输出（原文）", ""]
t06_footer = """## 观察

- **同步版本**：三次运行共 30 轮，每轮都是 `成功=120、退票=20、余票=0、订单=100`，`不变量违反 0 轮`、`check() 失败 0 次`、`运行时异常 0 次`。100 个座位对应 100 个有效订单，120 次订票成功 = 100 名订票乘客 + 20 名退票乘客各成功一次。
- **无同步版本**：三次运行分别有 6、5、5 轮在最终校验时违反不变量，且违反形态不同：
  - `A=0` 且 `B=96`（少于座位数）：4 个座位在 `ArrayDeque` 的并发修改中丢失，既不在可用座位集合里，也没有对应订单，`A+B` 由 100 掉到 96；
  - `B=101`、`B=103`（多于座位数）：出现**超额订票**，两个线程读到同一个队首座位号，或 `isEmpty()` 判断与 `pollFirst()` 取座之间被其他线程插入；
  - `Invalid validOrdersSet.size()`（A=0、B=100）：数量对得上，但「有效订单占用的座位号 ∪ 可用座位号」去重后不等于 C，说明同一座位号被分配给了两名乘客，或座位号在并发中丢失、重复。
  - 每次运行还伴随大量 `check()` 失败（1874～2330 次）和 `ConcurrentModificationException` / `NullPointerException`（13～19 次），说明单个操作内部就已经不一致。
- **无同步版本也有 4～5 轮「通过」**：这并不表示该版本正确。竞态是否表现取决于当次线程调度，未观察到错误不等于不存在错误，因此不能以「跑几次没出错」作为线程安全的依据。
- **同步版本多轮通过同样不构成对所有调度下正确性的证明**：正确性来自 `book` / `cancel` 把「检查」与「更新」放在同一个 `synchronized` 临界区内，以及 `check()` 在锁内读取一致快照，而不是来自测试通过次数。

## 其他两次运行的完整输出

见 `evidence/raw/p1-t06-run2.out`、`evidence/raw/p1-t06-run3.out`。

## 结论

对照实验达到了预期目的：在同一负载下移除 `synchronized` 后，三次运行全部复现了订单与座位丢失、超额订票和座位号重复分配（分别为 6/10、5/10、5/10 轮违反不变量）；保留同步保护的提交版本在 30 轮中全部满足状态不变量。无同步版本仅用于对照，不作为最终实现。
"""
write_md("p1-t06.md", t06_header, t06_mid + [fence(t06_raw)], t06_footer)
