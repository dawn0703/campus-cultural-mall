# AI 接手与协作约定

本文件面向在此仓库工作的 AI 编程助手。组员也应阅读。项目为“校园文创商品订购与自提系统”，成员为 Zhang（队长）、WRH、MZC。

## 接手时先做什么

1. 读取 README.md、docs/FEATURE_STATUS.md，确认当前功能完成情况。最初基线是可编译框架：业务接口主要返回 HTTP 501，不能据此声称商城业务已经实现。
2. 读取 design/03-三人架构与分工.md、design/02-接口契约.md、design/05-跨模块对接约定.md，以及 CONTRIBUTING.md。
   Zhang实现后的新增集成契约与剩余依赖见design/06-Zhang实现与队友对接.md；该文件存在时一并阅读。
3. 根据用户指定的身份，读取 tasks/Zhang.md、tasks/WRH.md 或 tasks/MZC.md，并对照 OWNERS.yml。检查当前分支和工作区，保留已有未提交修改。
4. 在对应分支工作：Zhang → zhang/core；WRH → wrh/catalog；MZC → mzc/pickup。身份未知时可以先检查和运行基线，但不要猜测角色后修改他人模块。
5. 开始时向组员简述理解的任务、将修改的模块和验收方法，然后完成一个可验证的任务。

## 责任和边界

- Zhang：common/config/auth/order/web、公共配置、数据库迁移和CI；订单生命周期的唯一事务协调者是 OrderCommands。
- WRH：catalog/cart/favorite、库存端口 InventoryPort、对应页面与持久化。
- MZC：pickup/admin、SlotCapacityPort、PickupPolicy、自提与后台页面。后台备货、取消和核销通过 OrderCommands 修改订单，不自建另一套订单状态机。
- 不跨模块直接引用 Mapper；需要新增跨模块能力时，先提出 application 层接口及文档变更，再由相关成员评审。不要为了独立编译而复制另一模块的实现。
- 业务端口加入调用方事务，不使用 REQUIRES_NEW 或私自提交。锁序按 design/05 执行。取消/改约释放名额；核销保留时段 booked_count。
- 客户端不能决定可信 userId、成交价格或库存覆盖值；身份来自服务端会话。保留角色、本人数据、自提点范围和CSRF检查。

## 实现与验证

- 技术栈为 JDK17、Maven3.9、Spring Boot、MyBatis、Thymeleaf、MySQL8。默认 scaffold 模式无需数据库；mysql 模式按 README 配置。
- 先运行 mvn verify，记录基线；代码修改后运行适用测试与 mvn verify。纯文档改动检查链接和 git diff --check 即可。
- 完成功能应包含服务、持久化、Controller对接、必要页面及有意义的测试。只有业务实现并验证后才能移除该功能的501占位。
- 现有安全/请求边界测试不能替代真实MySQL的事务和并发测试。不要用假数据、空成功返回或放开权限来让测试通过。
- 已共享SQL不加DROP、不改写历史迁移；新增有序迁移并交由Zhang审核。需要表结构时先读 database/001_schema.sql，不凭空使用不存在的表。
- 完成后更新 docs/FEATURE_STATUS.md、相关契约和任务复选框；报告修改内容、实际执行的检查及剩余问题。通过PR合并，避免直接向main推送业务代码。

## 本机与凭据

不提交 .env、密码、API密钥、target、runtime、原始模型响应或个人IDE配置。不打印密钥，不为使用AI而强制购买或接入外部API，不擅自调用收费服务。

图片资料由组员后续提供。不要重新下载素材，不用风景照充当文创商品照片。不要把另一位组员的代号当作GitHub账号。

不支持自动读取AGENTS.md的工具，请由组员明确要求它先阅读本文件及上面的文档。文档供接手参考，不能保证任何模型的输出正确；以接口、测试和组内评审为准。
