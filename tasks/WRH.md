# WRH：模块任务清单

成员：WRH；分支：`wrh/catalog`；主要目录：catalog、cart、favorite及对应页面/Mapper。

当前已提供Controller、DTO和Service/端口框架，业务实现未完成。先阅读README、CONTRIBUTING及design/03、05，运行mvn verify。

- [ ] W01：分类树、形式、商品搜索分页与详情；上架/下架/空状态。
- [ ] W02：SKU、价格和库存；InventoryPort；图片URL与上传验证；不提交素材照片。
- [ ] W03：购物车同款合并、1至99数量限制、更新删除所有权与结算选择。
- [ ] W04：收藏幂等新增/删除、列表及下架提示。
- [ ] W05：商品列表/详情/购物车/收藏/后台商品页面，分类与SKU测试。
- 必测：合并并发、价格不由客户端决定、下架后无法结算、跨用户购物车、收藏重复；与Zhang联测扣库存事务。

完成后补对应Service、Mapper、页面和测试，更新docs/FEATURE_STATUS.md，通过PR合并。不要把501改成无实际数据库操作的成功响应。
