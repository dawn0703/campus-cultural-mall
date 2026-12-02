# 昆仑集：队友复现与试用站交接

团队仓库收录前后端、模板、品牌素材、建表脚本和商品导入工具；试用交付包另带商品照片和演示 SQL。试用站、交付包和开发分支应来自同一提交。包中的演示库没有真实账号、订单、电话或密钥；以演示账号体验，勿填写真实个人信息。ASC 本地 PDF 不随包分发，研习社的原创样章及官方外链仍可用。

## Windows 本机复现

1. 解压团队复现包，打开 PowerShell 并切换到解压目录。安装 JDK 17 和 MySQL 8（推荐 8.0.44），把 `mysql.exe` 加到 PATH。仅使用 `java -jar` 时不需要 Maven。
2. 用自己的 MySQL 管理员账号创建**独立空库** `campus_kunlun_demo` 和本机应用账号。应用账号仅需该库的 `SELECT, INSERT, UPDATE, DELETE` 权限，不要用 root 启动商城。
3. 下列导入命令分别询问管理员密码，勿把密码写成命令参数。`-u root` 换成你的本机数据库管理账号。已导入的库不要重复执行；预约时段按首次运行当日起的未来七天生成。

   ```powershell
   mysql --default-character-set=utf8mb4 -u root -p campus_kunlun_demo -e 'source database/001_schema.sql'
   mysql --default-character-set=utf8mb4 -u root -p campus_kunlun_demo -e 'source demo-catalog.sql'
   mysql --default-character-set=utf8mb4 -u root -p campus_kunlun_demo -e 'source database/demo-pickup.sql'
   ```

   `demo-catalog.sql` 已包含分类和形式字典；不要再导入 `002_categories.sql`。若没有交付包，可以按 README 用 `001_schema.sql` 与 `002_categories.sql` 启动干净开发库，但不会有同一批商品和照片。

4. 在同一 PowerShell 设置自己的本地账号后启动。`Read-Host -MaskInput` 需要 PowerShell 7.2+；旧版可通过 IDE 启动配置或操作系统环境变量注入密码。启动目录应始终是解压目录（媒体目录为相对路径）。

   ```powershell
   $env:DB_URL = 'jdbc:mysql://127.0.0.1:3306/campus_kunlun_demo?serverTimezone=Asia/Shanghai&characterEncoding=utf8'
   $env:DB_USERNAME = Read-Host '本机应用账号'
   $env:DB_PASSWORD = Read-Host '本机应用账号密码' -MaskInput
   java -jar campus-craft.jar --spring.profiles.active=mysql,trial --server.address=127.0.0.1 --server.port=28091
   ```

5. 打开 `http://127.0.0.1:28091/`。注册新账号，进入任一商品详情、加入购物车、选择时段并提交，再取消检查库存恢复。`/products/rankings?demo=true` 可看标明为演示的榜单。商品图使用 `runtime/media`，保持子目录不变。工坊处理图片不上传，DeepSeek 不配置也能运行。

## 继续开发 / 临时试用

- 用交付包 `VERSION.txt` 指定的提交作基线，仓库里创建个人开发分支，按 `AGENTS.md` 和 `CONTRIBUTING.md` 测试后提 PR。修改源码后用 `mvn verify`（JDK 17、Maven 3.9），执行完整 MySQL 测试时单独使用 `campus_test_*`，不要连演示库。
- `mysql,trial` 禁止后台 UI/API，首页、注册及结算标出演示。需要调试后台时只在个人**本机**用 `mysql` profile，按运营指南创建自己的管理员账号。不要把开发环境暴露到公网。
- 对外使用 HTTPS 和独立库，仅转发试用站的 HTTP 服务，不转发数据库。启用 `SERVER_SERVLET_SESSION_COOKIE_SECURE=true` 和受信代理的转发头策略。临时隧道不保证稳定或长期可用；需要固定地址时使用受管域名或学校服务器。此版不是真实销售或支付站。
