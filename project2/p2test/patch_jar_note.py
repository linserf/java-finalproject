# -*- coding: utf-8 -*-
"""把「驱动 JAR 由教师提供、不随包提交」这一事实写进 README、REPORT 与待补清单。"""
import pathlib

readme = pathlib.Path("Final-学号/README.md")
t = readme.read_text(encoding="utf-8")

pairs = [
    (
        "| JDBC 驱动 | Xerial `sqlite-jdbc-3.51.0.0.jar`，存放于 `Project2/lib/`，离线可用 |",
        "| JDBC 驱动 | Xerial `sqlite-jdbc-3.51.0.0.jar`（版本 3.51.0.0），**由教师统一提供，不随本包提交**；放到 `Project2/lib/` 即可离线运行，说明见 `Project2/lib/README.md` |",
    ),
    (
        "`.vscode/launch.json` 提供了一键启动配置，工作目录（`cwd`）固定为工程根目录，这样 P2 中的相对路径 `./database/talk.db` 才能正确解析。",
        "`.vscode/launch.json` 提供了一键启动配置，工作目录（`cwd`）固定为工程根目录，这样 P2 中的相对路径 `./database/talk.db` 才能正确解析。\n\n"
        "`Project2/lib/` 里**没有打包 JDBC 驱动**：按指导书 §8.3，教师明确统一提供的本地 JAR 无需重复打包，只需注明版本、文件名和放置位置。拿到教师提供的 `sqlite-jdbc-3.51.0.0.jar` 后，放到 `Project2/lib/` 即可；`.vscode/settings.json` 中的相对路径 `lib\\sqlite-jdbc-3.51.0.0.jar` 已指向该位置，若公布的文件名或版本不同，只改这一处相对路径（不要改成绝对路径）。",
    ),
    (
        "2. 确认 Java Runtime 为 Zulu 25 FX（`Java: Configure Java Runtime`）；`lib/sqlite-jdbc-3.51.0.0.jar` 应出现在 Java Projects 视图的 Referenced Libraries 中。",
        "2. 确认 Java Runtime 为 Zulu 25 FX（`Java: Configure Java Runtime`）；把教师提供的 `sqlite-jdbc-3.51.0.0.jar` 放入 `Project2/lib/`，它应出现在 Java Projects 视图的 Referenced Libraries 中。",
    ),
    (
        "| 打包 | `lib/sqlite-jdbc-3.51.0.0.jar` 约 13.7 MiB，计入 ZIP 后总大小仍低于 15,000,000 字节上限。 |",
        "| 打包 | JDBC 驱动由教师统一提供，未随包提交；本包不含该文件时约 0.46 MB，远低于 15,000,000 字节上限。 |",
    ),
    (
        "│   ├── lib/sqlite-jdbc-3.51.0.0.jar    Xerial SQLite JDBC 驱动",
        "│   ├── lib/README.md                   驱动放置说明（JAR 由教师提供，不随包提交）",
    ),
    (
        "2. 确认 JDK 为 Zulu 25 FX、Referenced Libraries 中包含 `sqlite-jdbc-3.51.0.0.jar`。",
        "2. 确认 JDK 为 Zulu 25 FX；把教师提供的 `sqlite-jdbc-3.51.0.0.jar` 放入 `Project2/lib/`，确认它出现在 Referenced Libraries 中。",
    ),
]

for old, new in pairs:
    if old not in t:
        raise SystemExit("README NOT FOUND: " + old[:60])
    t = t.replace(old, new)
readme.write_text(t, encoding="utf-8", newline="\n")
print("README.md updated")

report = pathlib.Path("Final-学号/REPORT.md")
r = report.read_text(encoding="utf-8")
old = "Xerial `sqlite-jdbc-3.51.0.0.jar`（放于 `Project2/lib/`）"
new = "Xerial `sqlite-jdbc-3.51.0.0.jar`（由教师统一提供，放在 `Project2/lib/`，不随包提交）"
if old not in r:
    raise SystemExit("REPORT driver line not found")
r = r.replace(old, new)
report.write_text(r, encoding="utf-8", newline="\n")
print("REPORT.md updated")
