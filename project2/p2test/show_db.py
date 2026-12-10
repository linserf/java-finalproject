# -*- coding: utf-8 -*-
"""输出 talk.db 的表结构与每表行数，便于更新报告与 README。"""
import sqlite3
import sys

for path in sys.argv[1:]:
    con = sqlite3.connect(path)
    print("==", path)
    tables = [r[0] for r in con.execute("select name from sqlite_master where type='table' order by name")]
    for name in tables:
        sql = con.execute("select sql from sqlite_master where name=?", (name,)).fetchone()[0]
        count = con.execute("select count(*) from %s" % name).fetchone()[0]
        print("- %s (%d 行): %s" % (name, count, sql.replace("\n", " ")))
    con.close()
