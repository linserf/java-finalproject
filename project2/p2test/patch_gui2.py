# -*- coding: utf-8 -*-
"""登录动作前置：先把目标窗口移到 (5,5) 并置前，避免点击落到重叠的其他窗口上。"""
import pathlib

p = pathlib.Path("project2/p2test/gui.ps1")
raw = p.read_bytes()
bom = raw.startswith(b"\xef\xbb\xbf")
t = raw.decode("utf-8-sig")

old = """    'login' {
        $h = Get-Handle $Target
        $pwd = @{ Alice = 'password1'; Bob = 'password2'; Charlie = 'password3' }[$Target]
        $r = Get-Rect $h"""
new = """    'login' {
        $h = Get-Handle $Target
        $pwd = @{ Alice = 'password1'; Bob = 'password2'; Charlie = 'password3' }[$Target]
        # 三个窗口尺寸都大于屏幕的一半，登录前必须先移开并置前，否则点击会落到别的窗口上
        [void][W]::SetWindowPos($h, [IntPtr]::Zero, 5, 5, 0, 0, 0x0001 -bor 0x0004)
        [void][W]::Force($h)
        Start-Sleep -Milliseconds 400
        $r = Get-Rect $h"""
if old not in t:
    raise SystemExit("login block not found")
t = t.replace(old, new)
p.write_bytes((b"\xef\xbb\xbf" if bom else b"") + t.encode("utf-8"))
print("login action now moves window to (5,5) and forces foreground")
