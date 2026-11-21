# 数据库权限演示（Zhang）

已提供[scripts/demo_database_permissions.py](../../scripts/demo_database_permissions.py)，演示表级GRANT/REVOKE，与应用MEMBER/STAFF/ADMIN角色不同。只对新建随机临时账号授予指定库category表的SELECT，验证查询，再回收并验证拒绝；最后删除该临时账号。不会修改表数据或已有账号。

需Python3和mysql客户端。管理账号配置文件必须放项目外，由本机自行配置，不提交密码。在仓库根目录运行：

```shell
python scripts/demo_database_permissions.py --mysql /path/to/mysql --admin-config /private/path/admin-client.ini --database your_practice_database
```

本机已在独立测试库验证通过。结果写runtime/permissions-demo.json（不提交），记录临时账号是否实际清理。应用运行不使用root；建表迁移由管理账户执行，应用账户仅获得本库所需权限。临时演示账户不作为商城登录用户。

普通表级GRANT不保证“只能看本人订单”或员工所属点；这部分由Session身份和限定user_id/point_id的查询实现。不要把应用角色验证当成数据库账户授权演示。
