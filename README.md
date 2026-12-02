# 昆仑集：校园文创商品订购与自提系统

[![Java CI](https://github.com/dawn0703/campus-cultural-mall/actions/workflows/java-ci.yml/badge.svg)](https://github.com/dawn0703/campus-cultural-mall/actions/workflows/java-ci.yml)

Zhang（队长）、WRH、MZC 三人课程项目。商品栏目为“校园文创”和“青海本地特色文创”，第一版规划商品款式库存、购物车、收藏、下单、本人订单、自提预约与核销，采用自提时线下付款。

**三人生产代码已完成整合。** mysql模式支持账号、商品、购物车、收藏、订单、自提预约、后台备货与线下收款核销。MZC PR #8已合并并修复日期跨时区问题，WRH 复查改进见PR #10；独立测试库完整154项测试与真实Chrome表单流程通过。详细证据与限制见[功能状态](docs/FEATURE_STATUS.md)和[整合交接](docs/INTEGRATION_HANDOFF.md)。没有默认管理员，正式商品及照片由组员自行录入。

## 三人从这里接手

| 成员 | 主责 | 任务清单 | 分支 |
| --- | --- | --- | --- |
| Zhang | 公共基础、身份、数据库迁移、订单事务与整合 | [Zhang](tasks/Zhang.md) | `zhang/core` |
| WRH | 商品分类、SKU库存、购物车、收藏及对应页面 | [WRH](tasks/WRH.md) | `wrh/catalog` |
| MZC | 自提点时段、容量政策、核销入口与后台页面 | [MZC](tasks/MZC.md) | `mzc/pickup` |

先读[三人架构与分工](design/03-三人架构与分工.md)，再读[协作规范](CONTRIBUTING.md)。下单、取消、改约和核销的写事务由Zhang统一协调；WRH和MZC分别提供库存和容量端口，避免重复扣减及多套状态机。

使用AI协作时，先让AI阅读[AGENTS.md接手说明](AGENTS.md)，并明确告诉它“我是WRH”或“我是MZC”。文档包含阅读顺序、模块边界、分支和验收要求；不支持自动读取该文件的工具需要手动指定。

## 新版商城与队友复现

首页集成双分类轮播、预约入口、LuLu 导购、文创工坊、排行榜和青园研习社。新版源码、品牌资源和导入工具在仓库；完整演示商品与实拍图另通过团队复现包交付。Windows 启动、空库导入、演示账号和协作流程见[队友复现说明](docs/KUNLUN_TEAM_SETUP.md)。

## 快速启动

需要JDK17、Maven3.9.x。默认scaffold模式不需要数据库，直接启动：

```shell
mvn verify
mvn spring-boot:run
```

访问 http://127.0.0.1:28090/ 。商品工作区 `/products` 可公开查看；个人与后台页面受权限保护，匿名访问个人API会返回401；请在mysql模式先注册并登录。scaffold模式认证尚不可用，不能通过放开权限或写死管理员绕过。

已有打包文件时可运行 `java -jar target/campus-craft-0.1.0-SNAPSHOT.jar`。Windows也可用 `scripts/start-scaffold.ps1`。勿提交target、环境变量、密钥或个人IDE目录。

## 接MySQL

MySQL8.0.16以上；推荐小组统一8.0.44。先建自己电脑的空开发库，明确选中该库，依次执行 `database/001_schema.sql`、`database/002_categories.sql`。脚本没有DROP，不会自动覆盖已有表。

设置DB_URL、DB_USERNAME、DB_PASSWORD，参考[环境变量示例](.env.example)，使用mysql模式启动：

```shell
mvn spring-boot:run -Dspring-boot.run.profiles=mysql
```

`.env.example`只说明变量，不会被Spring自动加载。MySQL配置不会自动建表或填充账号；Zhang的认证/订单查询Mapper已实现，三人持久化与适配器已接入。首次管理员初始化与录入见docs/OPERATOR_GUIDE.md。数据库账户授权/回收权限按[权限演示说明](database/permissions/README.md)准备。

## 真实数据库测试

最新测试包含真实MySQL认证/页面联调、订单契约生命周期与并发检查。具体数量和边界见docs/VALIDATION.md。普通mvn verify在未配置数据库时跳过MySQL检查；完整验证须设置RUN_MYSQL_TESTS=true及DB_URL/DB_USERNAME/DB_PASSWORD，使用新建的campus_test_*独立库再运行mvn verify。测试会建表和写测试数据，禁止连接课程演示库或已有业务库。GitHub CI自动使用一次性MySQL服务；其密码仅供CI临时容器使用。

## 文件入口

- [需求与代码设计、E-R图](design/01-需求与代码设计.md)
- [接口契约](design/02-接口契约.md) / [代码路由与责任清单](design/04-代码路由与责任清单.md)
- [跨模块对接约定](design/05-跨模块对接约定.md) / [本轮实现与适配器要求](design/06-Zhang实现与队友对接.md)
- [HTML设计看板](design/设计总览.html)，下载后浏览器打开
- [验证记录](docs/VALIDATION.md) / [模型生成记录](docs/GENERATION.md)
- [说明书与答辩文件](docs/course-report/README.md) / [本机操作指南](docs/OPERATOR_GUIDE.md)
- [功能状态与验收](docs/FEATURE_STATUS.md) / [MZC接入与剩余联调](docs/INTEGRATION_HANDOFF.md)
- `src/main/java/cn/edu/qhucraft`：按模块归属编写的代码框架
- `database`：14表、分类字典及权限演示约定

技术版本：Java17、Spring Boot3.5.8、MyBatis Starter3.0.4、Spring Security、Thymeleaf、MySQL8；无需Vue、Redis、Docker或支付平台账户。

参考：newbee-ltd/newbee-mall（GPL-3.0），仅用于了解商城业务。此仓库未复制该参考仓库源码；以后实际复用时必须保留并遵守对应许可证，见[来源说明](NOTICE.md)。本私有仓库暂不设置开源许可证。
