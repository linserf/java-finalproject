# -*- coding: utf-8 -*-
"""把测试库路径改成不依赖作者本机目录的表述。"""
import pathlib

pairs = [
    (
        pathlib.Path("Final-学号/REPORT.md"),
        "测试使用独立数据库（工作目录 `p2test/run/`，测试前为空），随包提交的 `Project2/database/talk.db` 未被修改。",
        "测试使用独立数据库（临时工作目录下的 `database/talk.db`，测试前为空，由服务器 `Db.init()` 建表；复现方式见 `evidence/harness/p2/README.md`），随包提交的 `Project2/database/talk.db` 未被修改。",
    ),
    (
        pathlib.Path("Final-学号/evidence/p2-tests.md"),
        "| 数据库 | **独立测试库**：工作目录 `p2test/run/`，库文件 `database/talk.db`，本次测试前为空，由服务器 `Db.init()` 建表 |",
        "| 数据库 | **独立测试库**：临时工作目录下的 `database/talk.db`，本次测试前为空，由服务器 `Db.init()` 建表（复现方式见 `evidence/harness/p2/README.md`） |",
    ),
]

for path, old, new in pairs:
    t = path.read_text(encoding="utf-8")
    if old not in t:
        raise SystemExit("NOT FOUND in %s: %s" % (path, old[:50]))
    path.write_text(t.replace(old, new), encoding="utf-8", newline="\n")
    print("patched", path)
