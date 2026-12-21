<#
.SYNOPSIS
Logs when the owner presses and releases the movement keys, the keypad keys and the OBS
recording hotkeys while measuring Deadlock by hand.

.DESCRIPTION
Listens only. A low level keyboard hook stamps each event with the performance counter (well
under a millisecond) and hands every key on to Windows unchanged. Keys outside the list below
are never stored. It never sends, blocks or changes a key, and never touches Deadlock, its
files or its memory (rules: .claude/rules/minelock.md, Research and Valve's terms).

Logged keys: W, A, S, D, Space, both Shifts, both Ctrls, F13 (start recording), F15 (stop
recording), keypad 0 to 9, keypad minus and keypad Enter.

Output: a CSV under .local/parity/keys/ with lines "t_ms,key,state,injected", where t_ms counts
from the start of the log. Lines starting with # hold the start time and counter frequency.
Every line is written as soon as it is read, so closing the window loses nothing. Stop with
Ctrl+C or by closing the window.

.PARAMETER Out
Path of the CSV to write. Defaults to .local/parity/keys/keys-<date>-<time>.csv.

.PARAMETER SelfTest
Checks the key table, the line format and that the hook installs, then exits.

.EXAMPLE
powershell -ExecutionPolicy Bypass -File tools/parity/keys.ps1
#>
param(
  [string]$Out = '',
  [switch]$SelfTest
)

$ErrorActionPreference = 'Stop'

Add-Type -Language CSharp -TypeDefinition @'
using System;
using System.Collections.Concurrent;
using System.Collections.Generic;
using System.Diagnostics;
using System.Globalization;
using System.IO;
using System.Runtime.InteropServices;
using System.Text;
using System.Threading;

/// <summary>Passive key log for MineLock's Deadlock measurements.</summary>
public static class MineLockKeyLog {
  const int WH_KEYBOARD_LL = 13;
  const int WM_KEYDOWN = 0x100;
  const int WM_SYSKEYDOWN = 0x104;
  const uint WM_QUIT = 0x12;
  const uint LLKHF_EXTENDED = 0x01;
  const uint LLKHF_INJECTED = 0x10;

  [StructLayout(LayoutKind.Sequential)]
  struct KeyInfo {
    public uint vkCode;
    public uint scanCode;
    public uint flags;
    public uint time;
    public UIntPtr extraInfo;
  }

  [StructLayout(LayoutKind.Sequential)]
  struct Msg {
    public IntPtr hwnd;
    public uint message;
    public UIntPtr wParam;
    public IntPtr lParam;
    public uint time;
    public int x;
    public int y;
  }

  delegate IntPtr HookProc(int code, IntPtr wParam, IntPtr lParam);

  [DllImport("user32.dll", SetLastError = true)]
  static extern IntPtr SetWindowsHookEx(int id, HookProc proc, IntPtr module, uint threadId);

  [DllImport("user32.dll")]
  static extern bool UnhookWindowsHookEx(IntPtr hook);

  [DllImport("user32.dll")]
  static extern IntPtr CallNextHookEx(IntPtr hook, int code, IntPtr wParam, IntPtr lParam);

  [DllImport("user32.dll")]
  static extern int GetMessage(out Msg msg, IntPtr hwnd, uint min, uint max);

  [DllImport("user32.dll")]
  static extern bool PostThreadMessage(uint threadId, uint msg, UIntPtr wParam, IntPtr lParam);

  [DllImport("kernel32.dll")]
  static extern uint GetCurrentThreadId();

  [DllImport("kernel32.dll", CharSet = CharSet.Unicode)]
  static extern IntPtr GetModuleHandle(string name);

  // Kept in a field so the garbage collector never frees the callback while Windows holds it.
  static HookProc proc = OnKey;
  static readonly ConcurrentQueue<string> lines = new ConcurrentQueue<string>();
  static readonly Dictionary<string, bool> held = new Dictionary<string, bool>();
  static long start;
  static volatile bool running;

  /// <summary>Names a key the log keeps, or returns null for any other key.</summary>
  public static string Name(uint vk, uint scan, uint flags) {
    switch (vk) {
      case 0x57: return "w";
      case 0x41: return "a";
      case 0x53: return "s";
      case 0x44: return "d";
      case 0x20: return "space";
      case 0xA0: return "lshift";
      case 0xA1: return "rshift";
      case 0xA2: return "lctrl";
      case 0xA3: return "rctrl";
      case 0x7C: return "f13";
      case 0x7E: return "f15";
    }
    // Keypad keys by scancode, as Deadlock binds them, whatever the Num Lock state. Their
    // scancodes are shared with the arrow and editing keys, which carry the extended flag.
    bool extended = (flags & LLKHF_EXTENDED) != 0;
    if (extended) return scan == 0x1C ? "kp_enter" : null;
    switch (scan) {
      case 0x52: return "kp0";
      case 0x4F: return "kp1";
      case 0x50: return "kp2";
      case 0x51: return "kp3";
      case 0x4B: return "kp4";
      case 0x4C: return "kp5";
      case 0x4D: return "kp6";
      case 0x47: return "kp7";
      case 0x48: return "kp8";
      case 0x49: return "kp9";
      case 0x4A: return "kp_minus";
    }
    return null;
  }

  /// <summary>Formats one CSV line: milliseconds since the start, key, down or up, injected.</summary>
  public static string Line(long ticks, long frequency, string key, bool down, bool injected) {
    double ms = ticks * 1000.0 / frequency;
    return ms.ToString("F3", CultureInfo.InvariantCulture) + "," + key + "," +
        (down ? "down" : "up") + "," + (injected ? "1" : "0");
  }

  static IntPtr OnKey(int code, IntPtr wParam, IntPtr lParam) {
    long now = Stopwatch.GetTimestamp();
    if (code >= 0) {
      KeyInfo info = (KeyInfo)Marshal.PtrToStructure(lParam, typeof(KeyInfo));
      string key = Name(info.vkCode, info.scanCode, info.flags);
      if (key != null) {
        int message = wParam.ToInt32();
        bool down = message == WM_KEYDOWN || message == WM_SYSKEYDOWN;
        bool wasDown;
        held.TryGetValue(key, out wasDown);
        // Windows repeats key downs while a key is held; only changes are logged.
        if (down != wasDown) {
          held[key] = down;
          bool injected = (info.flags & LLKHF_INJECTED) != 0;
          lines.Enqueue(Line(now - start, Stopwatch.Frequency, key, down, injected));
        }
      }
    }
    return CallNextHookEx(IntPtr.Zero, code, wParam, lParam);
  }

  static IntPtr Install() {
    IntPtr hook = SetWindowsHookEx(WH_KEYBOARD_LL, proc, GetModuleHandle(null), 0);
    if (hook == IntPtr.Zero) {
      throw new InvalidOperationException("keyboard hook not installed, error " +
          Marshal.GetLastWin32Error());
    }
    return hook;
  }

  /// <summary>Installs the hook, then removes it: proves the hook works on this computer.</summary>
  public static void CheckHook() {
    UnhookWindowsHookEx(Install());
  }

  /// <summary>Logs keys to the given file until Ctrl+C or the window closes.</summary>
  public static void Run(string path) {
    Directory.CreateDirectory(Path.GetDirectoryName(Path.GetFullPath(path)));
    StreamWriter writer = new StreamWriter(path, false, new UTF8Encoding(false));
    writer.WriteLine("# minelock key log");
    writer.WriteLine("# started," + DateTime.Now.ToString("o", CultureInfo.InvariantCulture));
    writer.WriteLine("# frequency," + Stopwatch.Frequency.ToString(CultureInfo.InvariantCulture));
    writer.WriteLine("t_ms,key,state,injected");
    writer.Flush();
    running = true;
    start = Stopwatch.GetTimestamp();
    // Lines are written on their own thread, so the hook returns at once.
    Thread writing = new Thread(delegate () {
      while (running || !lines.IsEmpty) {
        string line;
        bool wrote = false;
        while (lines.TryDequeue(out line)) {
          writer.WriteLine(line);
          Console.WriteLine(line);
          wrote = true;
        }
        if (wrote) writer.Flush();
        Thread.Sleep(2);
      }
      writer.Dispose();
    });
    writing.IsBackground = true;
    writing.Start();
    uint threadId = GetCurrentThreadId();
    Console.CancelKeyPress += delegate (object sender, ConsoleCancelEventArgs e) {
      e.Cancel = true;
      PostThreadMessage(threadId, WM_QUIT, UIntPtr.Zero, IntPtr.Zero);
    };
    IntPtr hook = Install();
    Msg msg;
    while (GetMessage(out msg, IntPtr.Zero, 0, 0) > 0) { }
    UnhookWindowsHookEx(hook);
    running = false;
    writing.Join();
  }
}
'@

if ($SelfTest) {
  # Key table: each case is vk, scancode, flags and the expected name ('' for a key not logged).
  $cases = @(
    @(0x57, 0x11, 0, 'w'), @(0x20, 0x39, 0, 'space'), @(0xA0, 0x2A, 0, 'lshift'),
    @(0xA2, 0x1D, 0, 'lctrl'), @(0xA3, 0x1D, 1, 'rctrl'), @(0x7C, 0x64, 0, 'f13'),
    @(0x7E, 0x66, 0, 'f15'), @(0x61, 0x4F, 0, 'kp1'), @(0x23, 0x4F, 0, 'kp1'),
    @(0x23, 0x4F, 1, ''), @(0x0D, 0x1C, 1, 'kp_enter'), @(0x0D, 0x1C, 0, ''),
    @(0x6D, 0x4A, 0, 'kp_minus'), @(0x51, 0x10, 0, '')
  )
  foreach ($c in $cases) {
    $name = [MineLockKeyLog]::Name($c[0], $c[1], $c[2])
    if ($null -eq $name) { $name = '' }
    if ($name -ne $c[3]) { throw "key $($c[0]) $($c[1]) $($c[2]): got '$name', expected '$($c[3])'" }
  }
  $line = [MineLockKeyLog]::Line(12345, 1000000, 'w', $true, $false)
  if ($line -ne '12.345,w,down,0') { throw "line format: got '$line'" }
  [MineLockKeyLog]::CheckHook()
  Write-Output 'self test passed'
  exit 0
}

if (-not $Out) {
  $stamp = Get-Date -Format 'yyyyMMdd-HHmmss'
  $Out = Join-Path $PSScriptRoot "..\..\.local\parity\keys\keys-$stamp.csv"
}
$Out = [System.IO.Path]::GetFullPath($Out)
Write-Output "Logging keys to $Out"
Write-Output 'Press Ctrl+C or close this window to stop.'
[MineLockKeyLog]::Run($Out)
Write-Output "Stopped. Log: $Out"
