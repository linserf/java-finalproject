# -*- coding: utf-8 -*-
"""导出随包 talk.db 的内容，供报告/README 引用。"""
import sqlite3
import datetime

con = sqlite3.connect("project2/database/talk.db")
print("users")
for r in con.execute("select username, password, nickname, lastlogintime from user order by username"):
    print("  %s | %s | %s | %d" % (r[0], r[1], r[2], r[3]))
print("groups")
for r in con.execute("select g.groupid, g.groupname, g.admin, group_concat(m.member) "
                     "from chatgroup g left join groupmember m on g.groupid=m.groupid "
                     "group by g.groupid order by g.groupid"):
    print("  %s | %s | %s | %s" % r)
print("messages")
for r in con.execute("select id, sender, receiver, content, time, delivered from message order by id"):
    ts = datetime.datetime.fromtimestamp(r[4] / 1000).strftime("%Y-%m-%d %H:%M:%S")
    print("  %d | %s | %s | %s | %s | %d" % (r[0], r[1], r[2], r[3], ts, r[5]))
con.close()
