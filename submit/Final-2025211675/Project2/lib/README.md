# lib —— 本地依赖

本目录存放 Project 2 依赖的本地 JAR，随包提交，离线可用。

| 项目 | 内容 |
| --- | --- |
| 文件名 | `sqlite-jdbc-3.55.0.0-windows+mac.jar` |
| 内容 | Xerial SQLite JDBC 3.55.0.0，仅含 Windows 与 macOS 原生库的裁剪版（教师提供的小体积版本） |
| 大小 | 约 3.8 MiB |
| 引用方式 | `Project2/.vscode/settings.json` 的 `java.project.referencedLibraries` 已写作 `lib\\sqlite-jdbc-3.55.0.0-windows+mac.jar` |
| 许可 | Apache License 2.0（Xerial 项目） |

解压后在 VS Code 中打开 `Project2`，该 JAR 应出现在 Java Projects 视图的 Referenced Libraries 中，无需任何在线下载。

若需要替换成其他版本的驱动，把 JAR 放到本目录后，把 `settings.json` 里那条相对路径改成实际文件名即可；**不要改成绝对路径**，工程要求可复现、不依赖个人电脑目录。
