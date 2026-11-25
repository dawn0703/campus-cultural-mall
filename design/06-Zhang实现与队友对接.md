# Zhang 本轮实现与队友对接

日期：2026-11-21；分支：zhang/core。对应任务 Z01–Z05。原需求、角色和14张表保持一致，没有接管WRH/MZC业务实现。

## 已实现并可独立使用

- MySQL模式注册、登录、退出、本人信息；BCrypt、用户名规范化与唯一冲突、普通注册固定MEMBER、密码UTF-8字节限制、登录限流。
- 登录轮换已有会话ID、持久化SecurityContext并更新CSRF；每次请求刷新角色和自提点，禁用账号立即失效。没有默认管理员和演示登录账号。
- 本人订单分页、状态筛选、详情、商品/价格/地点时间快照、事件记录；他人订单和不存在订单均404。员工查询服务按所属点过滤，MZC后台Controller接线仍待其完成。
- 登录、注册、订单列表/详情、结算页面及同源API调用。地点/时段选择器读MZC接口；购物车、地点等未实现时显示不可用，不伪造数据。
- 下单、取消、改约、备货、核销的事务协调代码和订单三表Mapper；按固定锁序调用端口，整体回滚、幂等重放、条件更新及线下收款字段写入。
- CI加入独立MySQL服务，测试只允许campus_test_*库；GRANT/REVOKE演示脚本使用随机临时账号并清理。

默认scaffold模式继续无需数据库，认证和订单接口返回501；mysql模式真实认证/查询可用。写订单缺少队友适配器时明确501，不会扣库存或生成假订单。现有18项命令单元测试使用模拟端口，不是库存/容量MySQL并发验收。

## 新增的订单集成契约

契约放在order/application，是订单协调器需要的能力，不含队友实现。此次随PR提出，WRH/MZC接入前共同评审；不要在各自模块复制订单状态机。

| 负责人 | 必须提供的Spring Bean | 对接要求 |
| --- | --- | --- |
| WRH | InventoryPort | 保留原契约；商品/SKU升序锁、当前价格、条件扣减/恢复，失败抛异常 |
| WRH | OrderCartPort | 本人勾选购物车升序锁、锁后商品款式快照、精确删除条数；CheckoutLine/SkuSnapshot见接口 |
| MZC | SlotCapacityPort | 保留原契约；点和时段升序锁、占/放名额；void方法内部必须检查更新数，不足时抛异常 |
| MZC | PickupPolicy | 角色所属点、改约及核销政策；采用可注入Clock |
| MZC | OrderPickupPort | 查时段定位、锁后当前读、查写预约，返回精确影响行数；slot的point_id和起止时间不可原地变更 |

OrderPickupPort.describeSlot只用于定位不可变的点/时间信息；snapshotAfterLocks必须在调用方已锁点/时段后执行当前读（如SELECT ... FOR SHARE），不得返回MySQL可重复读事务的旧快照。findReservation在订单锁保护下读取；预约写入检查原状态BOOKED。

全部端口必须使用同一数据源、事务管理器和调用方事务，禁止REQUIRES_NEW、手动提交或独立数据源。下单入口必须拥有最外层事务，不能套在另一个事务中再尝试捕获重复键后重读。订单状态只能由OrderCommands推进。

OrderCommandConfiguration按需获取真实适配器；缺WRH实现时501标明WRH，WRH齐备但缺MZC时标明MZC。不能通过提供内存假实现、空方法或默认成功来解除保护。

## 对现有契约的兼容补充

- OrderCommands原方法签名保持；新增createWithOutcome供Controller区分首次201和重放200，create仍返回OrderView。
- OrderDetail增加联系人、快照预约、创建时间和事件；原五参数构造保留。OrderItemView增加imageUrl、lineAmount，原五参数构造保留。
- AuthService为Zhang内部接口，拆为register、authenticate、me(userId)；服务端身份目录为auth.ActorDirectory，其他模块不能调用UserMapper。
- 普通订单API已接OrderCommands/OrderQueries。MZC后台Controller目前仍是501，需自行接入这两个服务并落实核销入口限流；不要把未接线后台当作已经完成。

## 仍需三人联合验收

真实库存/容量最后一份争抢、并发同幂等键、满额改约保留旧预约、失败时购物车/库存/容量共同回滚，以及用户下单到后台核销的完整页面流程。这些需要队友适配器，当前未宣称通过。

Z05中最终合并、数据库全链路联调、课程报告与答辩整合留待各模块完成。本轮提供可审查PR，未自动合并或关闭整个Zhang任务。

## 2026年11月25日更新

PR #4已合并main，WRH的PR #5和#6也已合并。Zhang集成收尾提供DatabaseOrderCartPort与真实SQL购物车快照，并修复下架/禁用SKU取消恢复、商品详情实际操作、CSRF和注册提示。核心契约通过真实MySQL检查；库存与购物车不再缺失，剩余生产依赖为MZC的容量、政策和预约适配器。新增测试类中的SQL自提端口只用于验证契约，不会出现在应用Bean中。具体完成状态与后续接线见docs/INTEGRATION_HANDOFF.md。

## 三人生产验收完成

PR #8已审核合并，自提生产依赖已补齐。133项测试与正式Chrome购物至核销通过，详细证据见docs/VALIDATION.md及browser-acceptance-2026-11-25.json。早期“待MZC”的说明为历史记录，最新状态以docs/FEATURE_STATUS.md为准。Zhang Z04和Z05技术交付已完成，课程材料个人身份与各人心得由本人补填。
