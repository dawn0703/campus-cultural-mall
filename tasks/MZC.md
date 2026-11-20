# MZC：模块任务清单

成员：MZC；分支：`mzc/pickup`；主要目录：pickup、admin及对应页面/Mapper。

当前已提供Controller、DTO和Service/端口框架，业务实现未完成。先阅读README、CONTRIBUTING及design/03、05，运行mvn verify。

- [ ] M01：点和实际日期时段维护，重叠检测、容量不得小于已占数。
- [ ] M02：SlotCapacityPort、空余名额查询、改约政策；已关闭点不接受新预约。
- [ ] M03：核销政策、12位提货码限速验证、员工所属点和时段边界；经OrderCommands完成交付。
- [ ] M04：后台订单/备货/取消入口、点时段页面、核销工作台。
- [ ] M05：后台页面和角色/并发测试；核销记录与统计查询材料。
- 必测：跨点员工拒绝、满额改约保持原预约、起止边界、重复核销不重复写事件；与Zhang联测容量回滚。

完成后补对应Service、Mapper、页面和测试，更新docs/FEATURE_STATUS.md，通过PR合并。不要把501改成无实际数据库操作的成功响应。
