# 自提模块验收与统计材料

统计仅在授权的课程测试库中执行；结果不展示提货码、电话或客户姓名。下列查询按自提点和日期汇总，不代替应用的角色和所属点权限校验。将参数绑定为要查询的自提点编号以及北京时间区间 `[start, end)`。

```sql
SELECT p.id AS point_id, p.name, COUNT(*) AS completed_orders,
       COALESCE(SUM(o.paid_amount), 0) AS paid_total
FROM pickup_reservation r
JOIN pickup_slot s ON s.id = r.slot_id
JOIN pickup_point p ON p.id = s.point_id
JOIN mall_order o ON o.id = r.order_id
WHERE p.id = ? AND r.status = 'COLLECTED'
  AND r.verified_at >= ? AND r.verified_at < ?
GROUP BY p.id, p.name;
```

```sql
SELECT s.id, s.starts_at, s.ends_at, s.capacity, s.booked_count,
       COUNT(CASE WHEN r.status IN ('BOOKED', 'COLLECTED') THEN 1 END) AS actual_count
FROM pickup_slot s
LEFT JOIN pickup_reservation r ON r.slot_id = s.id
WHERE s.point_id = ? AND s.starts_at >= ? AND s.starts_at < ?
GROUP BY s.id, s.starts_at, s.ends_at, s.capacity, s.booked_count;
```

第二条用于核对名额计数；已核销预约仍计入名额。核销事件可在受控环境以 `order_event.event_type='COLLECT'` 查询，记录时间、订单号和经办人；截图前移除真实身份信息。SQL 使用数据库权限控制，不将数据库账号密码或客户信息提交到仓库。

已验证：独立MySQL测试库中的时段重叠并发创建、容量下限、名额占用释放及生产端口订单生命周期；浏览器完成管理员登录、创建地点和时段、按日期查询时段，以及普通用户下单、管理员备货和核销，数据库核对为一条核销事件。普通用户访问后台订单返回403；员工访问自提点管理返回403、访问订单入口返回200。订单分页以浏览器模拟分页响应测试。为立即进入核销窗口，仅在独立测试库修改测试时段；未修改业务时间规则。截图采用隔离库测试数据，最终报告中应结合队友整合后的页面截图。
