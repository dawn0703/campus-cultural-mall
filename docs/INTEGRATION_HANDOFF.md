# 三人整合交付

日期：2026-11-25。Zhang PR #4、#7，WRH PR #5、#6及MZC PR #8已合并。MZC核销时间跨时区缺陷已修正，UTC JVM与真实MySQL复验通过。

## 已完成

三人生产适配器同源同事务接入：账号与权限、商品分类/SKU库存、购物车和收藏、幂等下单、本人订单、取消、改约、后台订单备货、线下收款核销与所属点保护。133项完整检查0失败0跳过；真实Chrome表单完成选商品至核销，浏览器无pageerror。核销窗口使用真实时间等待，未修改库中时段来绕过规则。

测试与证据：docs/VALIDATION.md、verification-2026-11-25.json、browser-acceptance-2026-11-25.json。MySqlOrderLifecycleTest是早期契约测试；MySqlProductionPickupTest运行MZC生产适配器，故障注入场景仍明确使用测试适配器。PickupMySqlTest已统一到独立campus_test_*与RUN_MYSQL_TESTS，CI不再依赖MZC个人3307/root环境。

## 本机使用

启动入口仍在作业根目录“开发工具/启动我们的文创商城.ps1”。正式开发库不自动创建管理员、演示商品或默认密码。管理员初始化与录入步骤见docs/OPERATOR_GUIDE.md，照片由组员自行提供。

三人继续在本人分支工作，同步origin/main后再提交PR；不以本机旧副本覆盖已整合代码。后续WRH增强清单见WRH_REVIEW.md；大的模块改动由负责人自行处理，队长不统一调用模型重写。

## 提交前个人信息

Word/PDF和PPT已按真实实现整合；姓名、学号、班级、组号及本人心得须由组员确认填写。报告说明本轮没有新增浏览器截图，使用可复核测试与浏览器结果记录，不把虚构图片当证据。
