# 验证记录

日期：2026-11-21。验证对象为协作框架，未完成的业务不计入通过范围。

## 构建与自动测试

Windows、JDK17.0.21、Maven3.9.11；运行`mvn -B -ntp -Dfile.encoding=UTF-8 verify`成功，生成可执行Spring Boot JAR。

| 测试类 | 项数 | 结果 |
| --- | --- | --- |
| CatalogScaffoldTest | 5 | 通过 |
| CoreSecurityTest | 5 | 通过 |
| PickupScaffoldTest | 8 | 通过 |
| ScaffoldBoundaryTest | 6 | 通过 |
| 合计 | 24 | 0失败、0错误、0跳过 |

覆盖匿名/角色访问、CSRF有效令牌往返、未实现API明确501、库存字段请求边界、核销参数及统一返回等。部分测试使用模拟身份，不代表真实登录、订单或库存已实现。GitHub运行结果见[Java CI](https://github.com/dawn0703/campus-cultural-mall/actions/workflows/java-ci.yml)。

## 实际HTTP检查

运行打包JAR，默认scaffold模式不连接数据库；本机地址`http://127.0.0.1:28090`。

| 请求 | 实测状态 | 检查内容 |
| --- | --- | --- |
| GET / | 200 | 首页模板渲染，中文标题正确 |
| GET /products | 200 | 商品模块工作区 |
| GET /css/app.css | 200 | 样式文件可读取 |
| GET /api/v1/csrf | 200 | 返回非空令牌和请求头名 |
| GET /api/v1/products | 501 | 业务未实现时显式失败 |
| GET /api/v1/orders | 401 | 匿名不能读取订单 |
| POST /api/v1/auth/login，无CSRF | 403 | CSRF拦截有效 |

7项均符合预期。浏览器自动截图被工具策略拦截，未完成截图视觉检查；未将HTTP检查描述为视觉验收。运行日志、PID及临时HTTP结果仅保留本机runtime目录，不入库。

## SQL历史验证及限制

2026-11-20已在临时MySQL库执行建表和字典，检查外键、非负库存、容量、重复收藏和幂等键等约束，详见[数据库草案验证记录](../design/数据库草案验证.json)。该记录是SQL约束检查，不是Java业务或并发事务测试。

尚需完成：真实账号登录及会话生命周期、Mapper和服务实现、最后库存/名额并发争抢、下单与改约失败回滚、越权查询、重复取消/核销、业务页面交互和完整MySQL联调。任务归属见[功能状态](FEATURE_STATUS.md)及[三人分工](../design/03-三人架构与分工.md)。
