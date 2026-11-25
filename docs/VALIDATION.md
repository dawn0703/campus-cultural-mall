# 验证记录

日期：2026-11-21，Zhang个人分支。Windows、JDK17.0.21、Maven3.9.11、MySQL8.0.44。

## 构建与测试

在临时campus_test_zhang_*独立数据库设置RUN_MYSQL_TESTS=true及DB_URL/DB_USERNAME/DB_PASSWORD，执行mvn -B -ntp verify：79项，0失败、0错误、0跳过，JAR打包成功。测试后独立库及临时授权已清理。

| 测试类 | 项数 | 范围 |
| --- | --- | --- |
| DatabaseAuthServiceTest | 13 | BCrypt、注册、登录失败/禁用、角色/所属点 |
| LoginThrottleTest | 3 | 次数限制、窗口边界、IP隔离 |
| OrderQueriesTest | 10 | 所有权、员工范围、分页状态、快照和时间边界 |
| OrderCommandsTest | 18 | 模拟端口的幂等、取消、改约、核销及事务边界 |
| MySqlCoreIntegrationTest | 11 | 真实MySQL认证、会话轮换/退出、账号禁用/角色刷新、查询/快照、MyBatis事务回滚与条件支付字段 |
| CatalogScaffoldTest | 5 | 原商品框架权限边界 |
| CoreSecurityTest | 5 | 原公共安全边界 |
| PickupScaffoldTest | 8 | 原自提框架权限与参数 |
| ScaffoldBoundaryTest | 6 | CSRF契约、库存字段及核销请求边界 |

MySqlCoreIntegrationTest使用MockMvc+真实MySQL；部分CSRF请求使用Spring测试辅助器，包含真实令牌契约往返检查。它不是浏览器端到端验收。只有RUN_MYSQL_TESTS=true时启用；数据库名称必须campus_test_*，会写入测试数据，不清空已有表。

## 权限演示

scripts/demo_database_permissions.py已在独立测试库执行：确认category表、创建随机临时账号、GRANT SELECT、查询成功、REVOKE SELECT、查询被拒绝均通过，临时账号已删除。脚本不改表数据、不删除数据库或已有账户，不发布密码；本机报告保存在忽略的runtime目录。

## HTTP与前端

原始scaffold基线已通过首页/商品工作区/样式/CSRF/商品501/匿名订单401/无CSRF登录403共7项HTTP检查。本轮在本机mysql模式应用（127.0.0.1:28090）执行23次实际HTTP请求，全部符合预期：静态页面/资源200、匿名订单401、无CSRF登录403、真实注册201和登录200、本人信息与空订单200、错误分页400、未知订单404、普通成员后台403、订单/结算模板200、缺队友适配器下单501、退出200及退出后401。使用真实CookieJar并按接口返回的headerName携带CSRF，验证完成后精确删除此次临时账号。23次包含4次CSRF获取，不代表23个独立业务场景；本机原始报告位于忽略的runtime/live-http-smoke.json。JS文件经node --check语法检查通过。页面截图/浏览器交互尚未验收，原自动截图被工具策略拦截；没有再次尝试截图。

## 仍需联合验证

WRH/MZC端口尚未实现，因此真实库存与名额最后一份争抢、同键并发下单、购物车/库存/容量联合回滚、满额改约及完整备货核销流程未通过MySQL集成验收。18项命令测试使用模拟端口，只证明协调规则和调用/回滚边界。临时事务管理器不模拟数据库锁。

旧DDL约束检查见[历史记录](../design/数据库草案验证.json)；接口完成情况见[功能状态](FEATURE_STATUS.md)。CI的实际运行结果以[Java CI](https://github.com/dawn0703/campus-cultural-mall/actions/workflows/java-ci.yml)为准。

## 2026年11月25日集成收尾

在Zhang实现与最新WRH代码合并后，新建独立campus_test_zhang_*库，执行完整mvn verify：**104项，0失败、0错误、0跳过**。本轮新增MySqlOrderLifecycleTest共16项；MySqlCoreIntegrationTest由11项增至15项，其他测试不变。机器可读结果见[本轮验证清单](verification-2026-11-25.json)。该次测试库、临时授权和GRANT/REVOKE演示账号均已清理。

16项生命周期契约测试使用真实订单Mapper、身份目录、购物车与库存适配器，以及仅在测试类实例化的真实SQL自提契约适配器：同键重放/冲突、可信计价与快照、购物车越权、下架拒单、库存不足、占名额后异常、全部写入及删除购物车后异常共同回滚、下架/禁用款重复取消只恢复一次、满额与成功改约、跨点员工拒绝、核销起始包含/结束排除与重复收款保护、并发同键只一单、库存与容量分别争抢最后一份。该类不会注册自提生产Bean，不是MZC实现验收。

新增4项实际服务MockMvc检查：短密码中文错误、真实商品列表/详情渲染、登录后的购物车/收藏及跨用户保护、管理员商品/新建/编辑/分类页面。加购接口既定返回200，初次检查误预期201，修正测试后通过。它们不执行浏览器JavaScript。

本机应用在mysql配置下执行**28次真实HTTP请求**（包含获取CSRF令牌），注册登录/退出、本人订单、商品目录、购物车/收藏页面、越权、缺MZC下单501等均符合预期。使用真实CookieJar和返回的CSRF令牌/头，验证账号已精确删除。9个独立JS文件或内联脚本块经node --check通过。

尚未验证MZC正式适配器或真实用户从浏览器购物到后台核销全链路；不得把本轮104项核心检查写成商城全部完工。MZC接手步骤见[集成交接](INTEGRATION_HANDOFF.md)。

## 三人生产整合与WRH复查

PR #8已完成审核合并，DATETIME用JDBC4.2 LocalDateTime读取，修复UTC JVM与北京时间差8小时的问题。UTC JVM独立MySQL运行130项、2项原本机专用检查跳过；之后将这两项统一到公共隔离库并补3项WRH图片/分类回归，最终完整mvn verify为133项，0失败0错误0跳过。机器可读记录已更新。权限演示再次通过，测试库和临时授权清理。

真实Chrome通过隔离账号、生产Spring应用和真实MySQL完成登录→收藏→加购→结算→下单→管理员备货→真实等待预约窗口→核销→重复核销→本人查询。跨用户订单404、普通成员后台403、跨点员工备货/核销403亦通过。未截图、未模拟页面响应、未把测试适配器注册到应用，也未修改时段以跳过时间规则。最终数据库：订单COMPLETED，应付/实收25.00，库存8，时段计数1，COLLECT事件1。浏览器pageerror为0，证据见browser-acceptance-2026-11-25.json。早期的“未验收”说明仅代表当时状态，以本节为最新结论。

WRH复查与剩余非阻塞增强见WRH_REVIEW.md。浏览器登录脚本初次在无API脚本目的页等待超时（已补公共脚本）；另一次空员工列表被测试误判不可见，改为等待DOM存在并实际查询所属点列表。修正后整条真实流程通过。

## 2026年11月26日 WRH 复查改进

在独立 `campus_test_wrh` 数据库设置 `RUN_MYSQL_TESTS=true` 与测试库连接，执行完整 `mvn verify`：**154项，0失败、0错误、0跳过**。其中 WRH 21项（目录3、购物车4+并发1、收藏3、后台9、库存并发1）由 `WrhMySqlTestSupport` 自动初始化空库、每项随机建夹具并按 id 清理，不再读取未提交的 `runtime/seed-wrh.sql`；统一 `*Test` 命名后默认 verify 即可发现。

新增图片验证：1×1 真实 WebP（VP8L）经 TwelveMonkeys ImageIO 完整解码通过，PNG 伪装 WebP 被拒绝；两图上传、封面倒序、PNG 替换为 WebP、删除及剩余顺序重排通过。完整回归同时包含认证、订单、自提与 scaffold 测试。库存端口并发测试按 `MANDATORY` 契约在每个子线程显式开启事务。

本轮未修改数据库 DDL，库存流水表仅保留新增有序迁移建议。
