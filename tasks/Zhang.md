# Zhang：模块任务清单

成员：Zhang；分支：`zhang/core`；主要目录：common、config、auth、order、web、database和CI。

当前已提供Controller、DTO和Service/端口框架，业务实现未完成。先阅读README、CONTRIBUTING及design/03、05，运行mvn verify。

- [ ] Z01：维护公共配置、错误返回、异常处理、SessionUser、CSRF和三种角色。
- [ ] Z02：实现注册/登录/退出/me；BCrypt、账号唯一、禁用校验、会话固定攻击防护；不开放默认管理员。
- [ ] Z03：实现订单查询与DTO快照；对他人订单返回404；分页、状态筛选。
- [ ] Z04：实现幂等下单及服务端计价，组合WRH库存和MZC容量；取消不重复补库存/名额；改约与核销不重复执行。
- [ ] Z05：数据库迁移、GRANT/REVOKE演示、CI、主分支合并、全链路联调与报告整合。
- 必测：同键同请求只一单、不同请求409、最后库存/名额争抢、失败回滚、跨用户越权、重复取消/核销。

完成后补对应Service、Mapper、页面和测试，更新docs/FEATURE_STATUS.md，通过PR合并。不要把501改成无实际数据库操作的成功响应。
