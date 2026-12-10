# -*- coding: utf-8 -*-
"""给 gui.ps1 增加 launchone 动作：只启动一个指定账号的客户端并登记 PID。"""
import pathlib

p = pathlib.Path("project2/p2test/gui.ps1")
raw = p.read_bytes()
bom = raw.startswith(b"\xef\xbb\xbf")
t = raw.decode("utf-8-sig")

anchor = "    'login' {"
if anchor not in t:
    raise SystemExit("anchor not found")

addition = """    'launchone' {
        $javaw = Join-Path (Split-Path $java) 'javaw.exe'
        $p = Start-Process -FilePath $javaw -ArgumentList @('-cp', $cp, 'talk.client.Client') -PassThru `
            -RedirectStandardError (Join-Path $guiDir "$Target-stderr2.log")
        Start-Sleep -Milliseconds 2500
        $p.Refresh()
        for ($k = 0; $k -lt 10 -and $p.MainWindowHandle -eq 0; $k++) {
            Start-Sleep -Milliseconds 500
            $p.Refresh()
        }
        $st = Get-State
        $st | Add-Member -NotePropertyName $Target -NotePropertyValue $p.Id -Force
        $st | ConvertTo-Json | Set-Content $stateFile -Encoding utf8
        "launched $Target pid=$($p.Id) hwnd=$($p.MainWindowHandle)"
    }
"""

t = t.replace(anchor, addition + anchor, 1)
p.write_bytes((b"\xef\xbb\xbf" if bom else b"") + t.encode("utf-8"))
print("launchone added")
