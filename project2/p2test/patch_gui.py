# -*- coding: utf-8 -*-
"""把 gui.ps1 的登录点击坐标改成新登录窗口（400x300）的布局。"""
import pathlib

p = pathlib.Path("project2/p2test/gui.ps1")
raw = p.read_bytes()
bom = raw.startswith(b"\xef\xbb\xbf")
t = raw.decode("utf-8-sig")

old = "foreach ($step in @(@(250, 188, $Target), @(250, 278, $pwd), @(250, 335, $null))) {"
new = "foreach ($step in @(@(311, 222, $Target), @(311, 310, $pwd), @(311, 363, $null))) {"
if old not in t:
    raise SystemExit("login coords not found")
t = t.replace(old, new)
p.write_bytes((b"\xef\xbb\xbf" if bom else b"") + t.encode("utf-8"))
print("login coords updated")
