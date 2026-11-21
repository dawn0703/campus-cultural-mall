# 三人协作规范

成员分工以design/03-三人架构与分工.md和tasks各人清单为准，路径归属见OWNERS.yml。CODEOWNERS目前只有已确认的队长GitHub账号dawn0703；WRH和MZC的真实GitHub账号确认后再添加协作者，组内代号不等同GitHub账号。

若使用AI编程助手，先让它读取[AGENTS.md](AGENTS.md)，告知本人角色，再按本人任务逐项实现；对AI输出同样执行测试和PR评审。

## 克隆与分支

```shell
git clone https://github.com/dawn0703/campus-cultural-mall.git
cd campus-cultural-mall
git fetch origin
# 按本人身份三选一
git switch --track origin/zhang/core
git switch --track origin/wrh/catalog
git switch --track origin/mzc/pickup
```

已有本地分支时直接git switch对应分支。接到私有仓库邀请后才可克隆。先运行mvn verify，再mvn spring-boot:run查看框架；不要把返回501误认为接口完成。

## 一次PR的要求

1. 从最新main同步自己的分支；提交聚焦一个功能。
2. 实现对应Service、持久化和Controller，删除已完成部分的TODO；页面不能绕过Service直连数据库。
3. 请求身份来自SessionUser，使用ApiResponse与既定错误码；价格使用BigDecimal。
4. 每次改SQL追加迁移，写清执行顺序，队长审核；不要在已共享建表脚本中添加DROP。
5. mvn verify通过。真实库存/容量事务用专用MySQL集成测试；现有MockMvc权限测试不能代替并发业务测试。
6. 更新功能状态、报告材料及接口文档，提交PR；由轮换评审成员检查，队长合并。

## 防冲突边界

- Zhang维护pom、公共配置、认证、订单事务、全库迁移和CI。
- WRH维护catalog/cart/favorite及其页面；只有InventoryPort能提供库存写能力。
- MZC维护pickup/admin及其页面；后台推进订单需调用OrderCommands，不直接写订单表。
- MZC维护预约表的结构/查询，订单事务协调器Zhang在同一事务中写预约。改约与核销对接先按design/05约定联调。
- 三人不同时创建不同的ApiResponse、User对象、订单状态枚举或事务策略。

不要提交.env、数据库密码、API密钥、runtime、target、IDE私有目录、原始模型响应或未确认再使用授权的素材。模型生成结果必须检查，不执行模型输出中的任意命令。
