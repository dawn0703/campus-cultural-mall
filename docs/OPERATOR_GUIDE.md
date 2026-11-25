# 本机运行与演示说明

1. 用作业目录“开发工具/启动我们的文创商城.ps1”启动，访问http://127.0.0.1:28090/。
2. 自行注册普通成员。为需要管理的本人账号初始化ADMIN时，在本机DBeaver使用现有受限开发连接，先查询SELECT id,username,role FROM app_user WHERE username='实际注册用户名'；核对为自己的新账号，再执行UPDATE app_user SET role='ADMIN',assigned_pickup_point_id=NULL WHERE id=实际账号ID AND username='实际注册用户名' AND role='MEMBER'。不要把聊天里的占位词原样执行，也不要将所有用户改为管理员。
3. 重新登录管理账号，打开/admin/products/new，选叶子分类和商品形式，创建商品与首款式。初始库存为0；在编辑页库存调整后上架。按自己准备的照片上传，正式数据库未自动添加假商品。
4. 在/admin/pickup-points新建自提点，再选择日期创建未来时段。时间按北京时间，容量不得低于已有预约，时段不能重叠。
5. 使用普通成员浏览商品，收藏或加购物车，进入/checkout勾选商品、联系人、地点日期和时段后下单。
6. 管理员在/admin/orders备货，用户在本人详情查看12位提货码；到预约时段后，核销员在/admin/verify确认线下收款并核销。
7. STAFF由管理员在本机数据库按明确账号ID分配role='STAFF'及assigned_pickup_point_id=真实地点ID，不能不分配地点；其后台只能操作所属点订单。其他身份不应保留assigned_pickup_point_id。

数据库凭据继续保留于本机私有配置，不写入报告或Git。第一次没有商品是尚未录入，不是自动生成失败。参考商城与本项目使用不同端口，不要停止无关进程。
