# 三人集成状态与MZC接入步骤

更新：2026-11-25。MZC截图中的阻塞原因已核实：当时main没有Zhang认证和订单实现。PR #4现已合并，不能继续以“main没有认证订单”为阻塞原因。WRH的PR #5、#6亦已合并。MZC截至本轮检查尚无待审PR，远端分支尚未包含其本机实现。

## MZC下一步

在自己的本机先提交或妥善保存未提交工作，git fetch origin，将origin/main合入mzc/pickup；保留已有点/时段/容量代码，不用其他目录的旧副本覆盖核心。阅读design/06和本文件后接线：

- 提供mysql模式的SlotCapacityPort、PickupPolicy、OrderPickupPort真实Bean，同一数据源与外层事务；预约当前读使用FOR SHARE/FOR UPDATE，时段point_id及起止时间不可原地变更。
- 后台Controller通过OrderCommands执行备货、取消、核销，通过OrderQueries.listForStaff获取所属点订单，禁止直接写订单Mapper。
- 核销入口落实12位提货码、限流、STAFF所属点、confirmPaid和[start,end)窗口。
- 页面非GET请求先获取/api/v1/csrf的token和headerName；可复用/static/js对应站点/js/api.js的mallApi.request，上传需按返回headerName发送。不要直接以Cookie原文代替返回的掩码令牌。
- 提交到自己的mzc/pickup后发PR到main，写清真实数据库与页面检查结果。

Zhang已补OrderCartPort实际购物车适配器，订单缺依赖提示将指向MZC。WRH库存lockSkus允许读取下架/禁用款以便取消归还，下单仍在协调器和条件扣库存中检查在售状态；锁按商品和SKU逐主键升序执行。

## 验证的边界

MySqlOrderLifecycleTest对真实订单Mapper、身份目录、购物车与库存实现进行MySQL事务验证；MZC端口是仅在该测试类实例化的JdbcTemplate契约适配器，不是生产Bean，不会被应用扫描。它证明核心协调器在约定端口下的行为，不能证明MZC最终实现或用户到核销的完整页面流程。

MZC正式提交后，必须再以生产适配器执行并发同键、最后库存/名额、取消、满额改约、所属点越权、重复核销及完整浏览器流程。课程最终报告中的MZC截图与测试结论须以该次真实联调补齐。
