# WRH：模块任务清单

成员：WRH；分支：`wrh/catalog`；主要目录：catalog、cart、favorite及对应页面/Mapper。

三人生产实现已合并至 `main`（PR #5、#6、#10）。W01–W05 全部完成，独立 `campus_test_*` 测试库完整 `mvn verify` 154 项通过；实现细节与后续改进见下方各节记录。

- [x] W01：分类树、形式、商品搜索分页与详情；上架/下架/空状态。公开读侧已实现（分类树、形式字典、搜索分页、商品详情、空状态与在售过滤），`mvn verify` 通过、scaffold 边界测试保持 501；后台上下架写接口随 W02；真实 MySQL 集成验证留 W05。
- [x] W02：SKU、价格和库存；InventoryPort；图片URL与上传验证；不提交素材照片。已实现：InventoryPort 按商品→SKU 升序 `FOR UPDATE` 加锁、条件扣减/回滚，不开独立事务；后台商品创建/更新/上下架、SKU 创建/更新、库存调整、分类防环更新；图片类型与大小校验、UUID 落受控运行目录；价格后端聚合、DTO 不接收客户端定价。`mvn verify` 通过（24 项 scaffold 测试）；真实 MySQL 集成验证（含并发防超卖）留 W05。后台商品列表查询随 W05。
- [x] W03：购物车同款合并、1至99数量限制、更新删除所有权与结算选择。已实现：本人购物车列表（联表商品/SKU，后端取价与可售状态）、同款合并（行锁 + 唯一键兜底并发）、数量 1-99 边界、按本人所有权更新/删除（删除幂等）；加入不占库存，结算勾选与库存占用交订单侧。`mvn verify` 通过（24 项 scaffold 测试）；真实 MySQL 集成验证（合并并发、跨用户越权）留 W05。购物车页面随 W05。
- [x] W04：收藏幂等新增/删除、列表及下架提示。已实现：仅在售商品可收藏；主键 (user_id,product_id) 兜底幂等新增、幂等取消；分页列表联表商品与在售 SKU 最低价，下架商品保留并标注状态。`mvn verify` 通过（24 项 scaffold 测试）；真实 MySQL 集成验证（收藏重复、下架提示）留 W05。收藏页面随 W05。
- [x] W05：商品列表/详情/购物车/收藏/后台商品页面，分类与SKU测试。已实现：购物车页、收藏页、后台商品列表页（服务端渲染 + 原生 JS fetch 写交互，带 CSRF）；后台商品分页查询 API（关键词/状态筛选）；补充页面路由脚手架测试。`mvn verify` 通过（29 项 scaffold/页面测试）。本地开发库已连库核对只读目录查询与表约束；登录态 HTTP 联调、同款合并并发、跨用户越权、重复收藏、下架无法结算、库存防超卖及与 Zhang 库存事务联调已随三人整合完成；后台商品/SKU/库存/图片写表单页面已在联调阶段补全。
- 必测：合并并发、价格不由客户端决定、下架后无法结算、跨用户购物车、收藏重复；与Zhang联测扣库存事务。

## 本地开发库（2026-11-25）

- 本地 MySQL 8.0.46，库 `campus_cultural_mall`；种子脚本 `runtime/seed-wrh.sql`（`runtime/` 已 gitignore，不提交），可重复执行。
- 种子：3 用户（member1/member2/admin1，BCrypt 哈希在脚本内，本地明文见本机凭据文件）、6 商品（4 在售/1 下架/1 草稿）、9 SKU（含零库存款、禁用款）、1 张占位相对路径图、3 条购物车、3 条收藏。
- 已直连库并经公开接口核对：在售过滤、父分类展开子类、关键词搜索、ACTIVE SKU 最低价、禁用 SKU 排除、价格升序、跨用户购物车隔离、收藏在售/下架标注；CHECK 与唯一键边界（数量 1-99、同款 UK、收藏主键、价格>0、库存>=0、sku_code 唯一）均被数据库拒绝。
- 修复：`ProductMapper.xml` 的 LIKE `ESCAPE '\'` 在 MySQL 字符串中反斜杠被当作转义符导致 1064 语法错误，改为 `ESCAPE '\\'`。
- 仍待：登录实现后做购物车/收藏/后台写接口的 HTTP 登录态联调；与 Zhang 库存事务端到端联调。同款合并并发、库存防超卖已由本地并发集成测试覆盖（见下）。
- Service 层集成测试（mysql profile，`DB_URL` 环境变量存在才运行，否则跳过；`@Transactional` 回滚不污染种子，并发类在 finally 手动清理）：`CatalogServiceIT` 3 项、`CartServiceIT` 4 项、`FavoriteServiceIT` 3 项、`AdminCatalogServiceIT` 7 项、`CartMergeConcurrencyIT` 1 项、`InventoryConcurrencyIT` 1 项，连库实跑全绿（共 19 项）；默认 `mvn verify` 无库环境下 29 项 scaffold 全绿、IT 跳过。
- 本轮 IT 暴露并修复的真实缺陷：① `FavoriteMapper.listByUser` 的 `min_price` 列位置与 `FavoriteProductRow` 构造器参数错位，字符串状态列被装入 long 字段；② `findSkuForAdd` 复用 12 字段视图行导致列错位，已抽出精简校验行 `SkuCheckRow`；③ record 不可变、无 setter，`useGeneratedKeys` 无法回写自增主键，购物车插入改为同事务锁回该行取 id。
- 后台写侧主键回写已修复：`insertProduct`/`insertSku` 去掉 `useGeneratedKeys`，插入后在同一事务连接内用 `LAST_INSERT_ID()` 取回主键（`ProductMapper.lastInsertId`/`ProductSkuMapper.lastInsertId`），`createProduct`/`createSku` 返回真实自增 id。`AdminCatalogServiceIT` 连库通过（新建商品含初始 SKU、已有商品加 SKU 均回写真实 id）。
- 后台写表单页面已实现：`/admin/products/new`（商品+初始 SKU 创建）、`/admin/products/{id}/edit`（元数据保存、上下架、SKU 新增/编辑、库存调整、图片上传），原生 JS fetch 带 CSRF；新增后台详情查询 `AdminCatalogService.getProduct`（不限状态、含禁用 SKU 与图片），`AdminCatalogServiceIT` 已覆盖。登录态 HTTP 联调待登录实现后补。

## 收尾小项（2026-11-25，任务 #25）

- 注释清理：移除 cart/catalog/favorite 三个 `persistence/package-info.java` 中过时的 `TODO(WRH)` 占位注释，保留边界说明。
- 分类维护后端：`CategoryMapper`/XML 补全量查询、新增分类与 `LAST_INSERT_ID()` 取回主键；`AdminCatalogService` 补 `listCategoriesAdmin()`、`createCategory(CategoryWrite)`；抽出公共父级校验 `validateCategoryParent`（自身环、父级不存在、子类成环、二级父级必须为根）；Controller 补 `GET/POST /api/v1/admin/categories`。后台分类页 `/admin/categories`（新建/编辑共用表单，父级下拉仅列根分类，原生 JS fetch 带 CSRF）。`AdminCatalogServiceIT` 覆盖新建回写、编码唯一冲突、三级父级非法、父子环路。
- 并发争抢测试：`CartMergeConcurrencyIT`（多线程对同一用户同一 SKU 加购，断言合并为单行、数量等于成功请求数、不超 99）；`InventoryConcurrencyIT`（并发扣减，成功数不超过初始库存、剩余库存不为负，finally 归还）。
- 并发死锁处理：并发首次插入同一唯一键时 InnoDB 会仲裁死锁，已将购物车事务逻辑抽到 `CartTxService`，`CartServiceImpl.add` 在事务边界外对 `ConcurrencyFailureException`（死锁/锁等待）做有限次重试（3 次、退避 20ms），业务校验类异常不重试。
- 验证：连库 19 项 IT 全绿；默认 `mvn verify` 29 项 scaffold 全绿；核对种子未被污染（购物车 3、收藏 3、SKU 1031 库存 15）。

## 复查改进（2026-11-26）

- 图片：引入 TwelveMonkeys ImageIO WebP 解码器，JPEG/PNG/GIF/WebP 均完整解码并限制 2MB、4000 万像素；新增图片替换、删除、完整顺序校验与封面排序，每个商品最多 8 张。替换/删除后仅清理无引用的受管文件，物理删除在事务提交后执行。
- 后台体验：商品编辑页增加图片卡片、封面标识、前移/后移、替换和删除；库存调整改为带 SKU 上下文的内联表单，错误使用 `aria-live` 页面提示，提交期间禁用按钮。
- 测试：原 19 项种子依赖测试改为独立 `campus_test_*` 数据库与随机夹具，统一命名为 `*Test` 纳入默认 verify；新增 WebP 与图片管理 2 项，共 21 项。每项测试按 id 清理自己的用户、商品和分类，不清空共享表。
- 验证：独立 `campus_test_wrh` 数据库执行完整 `mvn verify`，154 项、0 失败、0 错误、0 跳过。
- 库存流水表：本轮不改历史 DDL。若课程需要台账，另提有序迁移（建议 `stock_ledger`：id、sku_id、delta、before_stock、after_stock、reason、actor_id、order_id、created_at；库存更新与流水写入必须同事务，并明确订单扣减/归还和后台调整的来源类型）。

完成后补对应Service、Mapper、页面和测试，更新docs/FEATURE_STATUS.md，通过PR合并。不要把501改成无实际数据库操作的成功响应。
