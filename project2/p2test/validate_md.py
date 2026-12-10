# -*- coding: utf-8 -*-
"""检查 Markdown 表格每行列数是否一致；表格内的转义竖线（\\|）不计为分隔符。"""
import sys


def cells(line):
    s = line.strip()
    s = s.replace("\\|", "\u0000")
    if s.startswith("|"):
        s = s[1:]
    if s.endswith("|"):
        s = s[:-1]
    return len(s.split("|"))


def check_file(path):
    lines = open(path, encoding="utf-8").read().splitlines()
    block, start, bad = [], 0, 0

    def check(block, start):
        nonlocal bad
        n = cells(block[0])
        for i, line in enumerate(block):
            if cells(line) != n:
                print("MISMATCH %s line %d: got %d, expected %d: %s"
                      % (path, start + i + 1, cells(line), n, line[:70]))
                bad += 1

    for i, line in enumerate(lines):
        if line.strip().startswith("|"):
            if not block:
                start = i
            block.append(line)
        else:
            if block:
                check(block, start)
                block = []
    if block:
        check(block, start)
    print("%s: lines=%d mismatches=%d" % (path, len(lines), bad))
    return bad


if __name__ == "__main__":
    total = 0
    for p in sys.argv[1:]:
        total += check_file(p)
    sys.exit(1 if total else 0)
