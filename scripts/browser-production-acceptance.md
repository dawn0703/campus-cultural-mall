# 浏览器验收脚本

browser-production-acceptance.cjs为已审查并实际运行的Chrome表单流程，不拍摄截图。需Node、Playwright模块和Chrome，以及隔离测试库上的实际mysql应用。仅对自己创建的隔离夹具使用，不对他人的演示库执行。

本机环境：PLAYWRIGHT_MODULE为已安装playwright模块路径，CHROME_PATH为Chrome程序路径，MALL_E2E_CONFIG为项目外或忽略runtime中的私有JSON，MALL_E2E_RESULT为输出JSON路径。配置包含baseUrl、四个账号admin/member/other/staff的username/password、productId、skuId、pointId、slotId、slotDate及startsAt。staff须属于另一自提点；商品库存10单价12.50；时段在执行开始约50秒后开始且还有名额。

先通过应用注册随机测试账号，仅在独立campus_test_*数据库中分配测试管理员和核销员，使用正式API创建商品/库存与时段。运行node scripts/browser-production-acceptance.cjs。配置文件含密码，不提交也不发到聊天，测试结束后删除；隔离库和其临时授权由调用者清理。

脚本真实点击收藏、加购、提交订单、备货和核销；其他角色的权限检查使用同一浏览器会话发真实请求。最终数据库金额/库存/容量/事件计数由本轮本机验收驱动核对，汇总见docs/browser-acceptance-2026-11-25.json。
