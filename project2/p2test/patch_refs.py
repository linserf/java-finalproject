# -*- coding: utf-8 -*-
"""修正映射表中过期的截图文件名。"""
import pathlib

p = pathlib.Path("Final-2025211675/REPORT.md")
t = p.read_text(encoding="utf-8")

pairs = [
    ("`evidence/screenshots/Charlie-17-history.png`", "`evidence/screenshots/Alice-n12-history.png`"),
    ("`evidence/screenshots/Bob-12-typing.png` 等", "`evidence/screenshots/Alice-n06-typing.png` 等"),
]
for old, new in pairs:
    assert old in t, old
    t = t.replace(old, new)

p.write_text(t, encoding="utf-8", newline="\n")
print("screenshot refs fixed")
