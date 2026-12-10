# 校园社团活动报名系统使用说明

在 Windows 上用 Java 桌面窗口运行。准备 JDK 17 或更新版本、MySQL 8.0 或 8.4。用源码构建时还需要 Maven，或在 IntelliJ IDEA 中打开 Maven 工程。

[查看 Swing 登录界面](运行截图/账号登录.png)。登录页插画随工程打包，位于 `src/main/resources/images/campus-club-fair.png`。

## 初始化 MySQL

从工程根目录打开终端，运行下面的命令并输入一个专供本机演示的密码。命令生成 `database/02-demo-data.local.sql`，其中的演示密码哈希只保存在本机。已有演示账号继续使用首次导入时的密码。

```powershell
java tools/GenerateDemoData.java
```

用有建库和建用户权限的 MySQL 账号登录。

```powershell
mysql -h 127.0.0.1 -u root -p --default-character-set=utf8mb4
```

在 MySQL 提示符下依次执行以下命令。第二个脚本建立测试用的虚构账号和活动。

```sql
SOURCE database/01-schema.sql;
SOURCE database/02-demo-data.local.sql;
CREATE USER 'club_app'@'127.0.0.1' IDENTIFIED BY '这里改成自己的数据库密码';
GRANT SELECT, INSERT, UPDATE ON campus_club.* TO 'club_app'@'127.0.0.1';
EXIT;
```

将 `config.example.properties` 复制为 `config.properties`，填写 `db.password`。MySQL 使用其他端口时，同时修改 `db.url`。程序也会读取 `CLUB_DB_URL`、`CLUB_DB_USER` 和 `CLUB_DB_PASSWORD` 环境变量，环境变量优先。

## 启动

在工程目录构建源码并运行。

```powershell
mvn package
java -jar .\target\club-signup-1.0.0.jar
```

在 IntelliJ IDEA 中打开 `pom.xml`，将项目 SDK 设为 JDK 17 或更新版本，运行 `cn.campus.club.App` 的 `main` 方法。运行配置的工作目录设为工程根目录。也可以在启动命令或 IDE 的程序参数中提供配置文件的绝对路径。

## 演示账号

以下账号使用生成演示数据时输入的密码。应用密码用于桌面窗口，数据库密码填入配置文件。

| 账号 | 身份 |
| --- | --- |
| `organizer` | 校园摄影社负责人 |
| `organizer2` | 校园阅读社负责人 |
| `student1` | 演示学生 A |
| `student2` | 演示学生 B |
| `student3` | 演示学生 C |

## 现场操作顺序

1. 用 `organizer` 登录，点击「发布活动」。填写活动名称、地点、名额和时间。可把名额设为 1，报名截止和活动开始设为同一个未来时刻，预留切换账号所需时间。
2. 用 `student1` 登录，在「活动大厅」选中新活动，点击「报名 / 候补」，确认「我的报名」显示「报名成功」。用 `student2` 对同一活动操作，应看到「候补中」。
3. 用 `student1` 在「我的报名」中取消对应记录。切回 `student2` 并刷新，应看到「报名成功」。负责人可以刷新名单核对。
4. 新活动开始后，用 `organizer` 选择活动并查看名单，选中正式报名的学生并签到，实到人数应从 0 变为 1。也可直接使用已开始的预置活动「街拍作品交流」演示签到。
5. 再用 `organizer2` 登录，核对其工作台仅列出校园阅读社的活动。

预置活动「摄影分享会」可用于直接练习候补。演示会保留操作记录，重跑时可发布一个新活动。

## 开发验证

`MySqlVerification` 使用真实 MySQL 检查权限、重复报名、截止时间、候补顺序、签到统计和报名并发。完整步骤与预期结果见[测试用例](测试用例.md)。先在专用测试库导入建表脚本和本地生成的演示数据，给验证账号额外授予该库的 `DELETE` 权限，用来清理本次验证生成的活动。运行验证前，将 `CLUB_DEMO_PASSWORD` 设为本机演示账号的密码。

```powershell
mvn package
java -cp "target\test-classes;target\club-signup-1.0.0.jar" cn.campus.club.MySqlVerification "测试用配置文件的路径"
```

连接失败时确认 MySQL 已启动，并核对配置文件的端口、库名、账号以及运行工作目录。

## 提交 PR

在 GitHub 上 Fork 本仓库，从 `main` 创建分支并提交改动。把分支推到自己的 Fork 后，向本仓库的 `main` 发起 Pull Request，并简要说明改动和验证结果。

## 参考资料

[Oracle Swing 表格文档](https://docs.oracle.com/javase/tutorial/uiswing/components/table.html) · [MySQL Connector/J 手册](https://dev.mysql.com/doc/connector-j/en/) · [MySQL InnoDB 锁定读](https://dev.mysql.com/doc/refman/8.0/en/innodb-locking-reads.html)

## 插画来源

登录页插画使用 Codex 内置生图功能生成。源图随工程保存在 `src/main/resources/images/campus-club-fair.png`。

<details>
<summary>查看生图提示词</summary>

> Use case: illustration-story. Create a polished landscape editorial illustration asset for the image side of a Chinese university club activity desktop application's login screen. Scene: students arranging a small campus club fair under trees in a university courtyard, with a camera, a book, and a folding table. Stylish hand-drawn print illustration, subtle paper grain, confident flat shapes, sophisticated and friendly, clear visual hierarchy. Deep ink evergreen #142F2B, pine #225A46, pale sage #DCE9DF, warm cream #F5F0E2, selective muted terracotta accents. Strong simple grouped foreground subjects, subjects visible within center 65 percent so the image can crop at the edges; subtle architecture and trees fill frame. Balanced scene suited to 550 by 470 crop. Edge-to-edge image, no frames, no lettering, no numbers, no emblems or logos, no watermarks, no fake UI.

</details>
