param(
    [string]$Action = 'launch',
    [string]$Target = 'Alice',
    [string]$Text = '',
    [int]$X = 0,
    [int]$Y = 0,
    [int]$W = 0,
    [int]$H = 0,
    [int]$WaitMs = 600
)

Add-Type -AssemblyName System.Windows.Forms
Add-Type -AssemblyName System.Drawing

if (-not ('W' -as [type])) {
    Add-Type @"
using System;
using System.Runtime.InteropServices;
public class W {
    [DllImport("user32.dll")] public static extern bool SetForegroundWindow(IntPtr h);
    [DllImport("user32.dll")] public static extern bool SetWindowPos(IntPtr h, IntPtr after, int x, int y, int cx, int cy, uint flags);
    [DllImport("user32.dll")] public static extern bool GetWindowRect(IntPtr h, out RECT r);
    [DllImport("user32.dll")] public static extern bool SetCursorPos(int x, int y);
    [DllImport("user32.dll")] public static extern void mouse_event(uint f, uint dx, uint dy, uint d, IntPtr e);
    [DllImport("user32.dll")] public static extern bool SetProcessDPIAware();
    [DllImport("user32.dll")] public static extern bool SetProcessDpiAwarenessContext(IntPtr ctx);
    [DllImport("user32.dll")] public static extern IntPtr GetForegroundWindow();
    [DllImport("user32.dll")] public static extern uint GetWindowThreadProcessId(IntPtr h, out uint pid);
    [DllImport("kernel32.dll")] public static extern uint GetCurrentThreadId();
    [DllImport("user32.dll")] public static extern bool AttachThreadInput(uint a, uint b, bool attach);
    [DllImport("user32.dll")] public static extern bool BringWindowToTop(IntPtr h);
    [StructLayout(LayoutKind.Sequential)] public struct RECT { public int Left, Top, Right, Bottom; }

    // 单纯 SetForegroundWindow 会被前台锁拒绝，先附加到当前前台线程再置前
    public static void Force(IntPtr h) {
        IntPtr fg = GetForegroundWindow();
        uint pid;
        uint fgThread = GetWindowThreadProcessId(fg, out pid);
        uint my = GetCurrentThreadId();
        bool attached = false;
        if (fgThread != my && fgThread != 0) { attached = AttachThreadInput(my, fgThread, true); }
        BringWindowToTop(h);
        SetForegroundWindow(h);
        if (attached) { AttachThreadInput(my, fgThread, false); }
    }
}
"@
}

# 让本进程按物理像素工作，否则 GetWindowRect 与 CopyFromScreen 在高 DPI 下坐标不一致
try { [void][W]::SetProcessDpiAwarenessContext([IntPtr]::new(-4)) } catch { try { [void][W]::SetProcessDPIAware() } catch { } }

$root = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
$p2 = Split-Path -Parent $PSScriptRoot
$guiDir = Join-Path $PSScriptRoot 'raw\gui'
New-Item -ItemType Directory -Force -Path $guiDir | Out-Null
$stateFile = Join-Path $guiDir 'pids.json'

$java = 'C:\Program Files\Zulu\zulu-25\bin\java.exe'
# 兼容两种布局：开发时 project2/p2test/gui.ps1；提交包内 evidence/harness/p2/gui.ps1
if (Test-Path (Join-Path $p2 'p2test\bin')) {
    $bin = Join-Path $p2 'p2test\bin'
    $jar = Join-Path $p2 'lib\sqlite-jdbc-3.51.0.0.jar'
}
else {
    $pkg = Split-Path -Parent (Split-Path -Parent (Split-Path -Parent $PSScriptRoot))
    $bin = Join-Path $pkg 'evidence\harness\bin'
    $jar = Join-Path $pkg 'Project2\lib\sqlite-jdbc-3.51.0.0.jar'
}
$cp = "$bin;$jar"

function Get-State {
    if (Test-Path $stateFile) { Get-Content $stateFile -Raw | ConvertFrom-Json } else { [pscustomobject]@{} }
}

function Get-Handle([string]$name) {
    $st = Get-State
    $procId = $st.$name
    if (-not $procId) { throw "no pid for $name" }
    $p = Get-Process -Id $procId -ErrorAction SilentlyContinue
    if (-not $p) { throw "process $name ($procId) is gone" }
    $p.Refresh()
    if ($p.MainWindowHandle -eq 0) { Start-Sleep -Milliseconds 500; $p.Refresh() }
    if ($p.MainWindowHandle -eq 0) { throw "no window for $name" }
    return $p.MainWindowHandle
}

function Get-Rect($h) {
    $r = New-Object W+RECT
    [void][W]::GetWindowRect($h, [ref]$r)
    return $r
}

function Shot([string]$name, [string]$label) {
    $h = Get-Handle $name
    [void][W]::Force($h)
    Start-Sleep -Milliseconds 400
    $r = Get-Rect $h
    $w = $r.Right - $r.Left
    $hh = $r.Bottom - $r.Top
    $bmp = New-Object System.Drawing.Bitmap $w, $hh
    $g = [System.Drawing.Graphics]::FromImage($bmp)
    $g.CopyFromScreen($r.Left, $r.Top, 0, 0, (New-Object System.Drawing.Size $w, $hh))
    $g.Dispose()
    $path = Join-Path $guiDir ("{0}-{1}.png" -f $name, $label)
    $bmp.Save($path, [System.Drawing.Imaging.ImageFormat]::Png)
    $bmp.Dispose()
    "shot: $path  rect=($($r.Left),$($r.Top))-($($r.Right),$($r.Bottom))"
}

switch ($Action) {
    'launch' {
        $names = @('Alice', 'Bob', 'Charlie')
        $javaw = Join-Path (Split-Path $java) 'javaw.exe'
        $pids = [ordered]@{}
        $i = 0
        foreach ($n in $names) {
            $p = Start-Process -FilePath $javaw -ArgumentList @('-cp', $cp, 'talk.client.Client') -PassThru `
                -RedirectStandardError (Join-Path $guiDir "$n-stderr.log")
            Start-Sleep -Milliseconds 2500
            $p.Refresh()
            for ($k = 0; $k -lt 10 -and $p.MainWindowHandle -eq 0; $k++) {
                Start-Sleep -Milliseconds 500
                $p.Refresh()
            }
            if ($p.MainWindowHandle -ne 0) {
                [void][W]::SetWindowPos($p.MainWindowHandle, [IntPtr]::Zero, (20 + $i * 560), 20, 0, 0, 0x0001 -bor 0x0004)
            }
            $pids[$n] = $p.Id
            "launched $n pid=$($p.Id) hwnd=$($p.MainWindowHandle)"
            $i++
        }
        $pids | ConvertTo-Json | Set-Content $stateFile -Encoding utf8
        Start-Sleep -Milliseconds 800
    }
    'launchone' {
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
    'login' {
        $h = Get-Handle $Target
        $pwd = @{ Alice = 'password1'; Bob = 'password2'; Charlie = 'password3' }[$Target]
        # 三个窗口尺寸都大于屏幕的一半，登录前必须先移开并置前，否则点击会落到别的窗口上
        [void][W]::SetWindowPos($h, [IntPtr]::Zero, 5, 5, 0, 0, 0x0001 -bor 0x0004)
        [void][W]::Force($h)
        Start-Sleep -Milliseconds 400
        $r = Get-Rect $h
        # 依次点击用户名框、密码框、登录按钮：鼠标点击会同时激活窗口并让控件获得焦点，比依赖 Tab 顺序可靠
        foreach ($step in @(@(311, 222, $Target), @(311, 310, $pwd), @(311, 363, $null))) {
            $sx = $r.Left + $step[0]
            $sy = $r.Top + $step[1]
            [void][W]::SetCursorPos($sx, $sy)
            Start-Sleep -Milliseconds 150
            [W]::mouse_event(0x0002, 0, 0, 0, [IntPtr]::Zero)
            [W]::mouse_event(0x0004, 0, 0, 0, [IntPtr]::Zero)
            Start-Sleep -Milliseconds 250
            if ($step[2]) {
                [System.Windows.Forms.SendKeys]::SendWait($step[2])
                Start-Sleep -Milliseconds 200
            }
        }
        Start-Sleep -Milliseconds ($WaitMs + 1200)
        "login sent for $Target"
    }
    'shot' { Shot $Target $Text }
    'keys' {
        $h = Get-Handle $Target
        [void][W]::Force($h)
        Start-Sleep -Milliseconds 300
        [System.Windows.Forms.SendKeys]::SendWait($Text)
        Start-Sleep -Milliseconds 300
        "keys sent to ${Target}: $Text"
    }
    'clickin' {
        $h = Get-Handle $Target
        [void][W]::Force($h)
        Start-Sleep -Milliseconds 300
        $r = Get-Rect $h
        $sx = $r.Left + $X
        $sy = $r.Top + $Y
        [void][W]::SetCursorPos($sx, $sy)
        Start-Sleep -Milliseconds 120
        [W]::mouse_event(0x0002, 0, 0, 0, [IntPtr]::Zero)
        [W]::mouse_event(0x0004, 0, 0, 0, [IntPtr]::Zero)
        Start-Sleep -Milliseconds $WaitMs
        "clicked $Target at screen ($sx,$sy) = window offset ($X,$Y)"
    }
    'click' {
        [void][W]::SetCursorPos($X, $Y)
        Start-Sleep -Milliseconds 120
        [W]::mouse_event(0x0002, 0, 0, 0, [IntPtr]::Zero)
        [W]::mouse_event(0x0004, 0, 0, 0, [IntPtr]::Zero)
        Start-Sleep -Milliseconds $WaitMs
        "clicked screen ($X,$Y)"
    }
    'move' {
        $h = Get-Handle $Target
        [void][W]::SetWindowPos($h, [IntPtr]::Zero, $X, $Y, 0, 0, 0x0001 -bor 0x0004)
        Start-Sleep -Milliseconds 300
        $r = Get-Rect $h
        "moved $Target to ($($r.Left),$($r.Top)) size=$($r.Right - $r.Left)x$($r.Bottom - $r.Top)"
    }
    'resize' {
        $h = Get-Handle $Target
        $r = Get-Rect $h
        [void][W]::SetWindowPos($h, [IntPtr]::Zero, $r.Left, $r.Top, $W, $H, 0x0004)
        Start-Sleep -Milliseconds 600
        $r2 = Get-Rect $h
        "resized $Target to size=$($r2.Right - $r2.Left)x$($r2.Bottom - $r2.Top)"
    }
    'stop' {
        $st = Get-State
        foreach ($prop in $st.PSObject.Properties) {
            Stop-Process -Id $prop.Value -Force -ErrorAction SilentlyContinue
            "stopped $($prop.Name) ($($prop.Value))"
        }
        Remove-Item $stateFile -Force -ErrorAction SilentlyContinue
    }
    default { "unknown action: $Action" }
}
