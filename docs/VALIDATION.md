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
