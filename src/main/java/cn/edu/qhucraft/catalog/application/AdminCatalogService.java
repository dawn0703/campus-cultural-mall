package cn.edu.qhucraft.catalog.application;

import cn.edu.qhucraft.catalog.application.AdminCatalogViews.AdminProductView;
import cn.edu.qhucraft.catalog.application.AdminCatalogViews.AdminStatusView;
import cn.edu.qhucraft.catalog.application.AdminCatalogViews.ImageView;
import cn.edu.qhucraft.catalog.application.AdminCatalogViews.StockView;
import cn.edu.qhucraft.catalog.application.CatalogDtos.CategoryView;
import cn.edu.qhucraft.catalog.application.CatalogDtos.ProductDetail;
import cn.edu.qhucraft.catalog.application.CatalogDtos.SkuView;
import cn.edu.qhucraft.common.PageResult;
import cn.edu.qhucraft.catalog.web.AdminCatalogDtos.CategoryWrite;
import cn.edu.qhucraft.catalog.web.AdminCatalogDtos.ImageOrder;
import cn.edu.qhucraft.catalog.web.AdminCatalogDtos.ProductCreate;
import cn.edu.qhucraft.catalog.web.AdminCatalogDtos.ProductWrite;
import cn.edu.qhucraft.catalog.web.AdminCatalogDtos.SkuWrite;
import cn.edu.qhucraft.catalog.web.AdminCatalogDtos.StatusUpdate;
import cn.edu.qhucraft.catalog.web.AdminCatalogDtos.StockAdjustment;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * 后台商品/SKU/图片写服务契约。实现仅在 mysql profile 装配。
 *
 * <p>说明：请求记录当前沿用 web 层 AdminCatalogDtos（脚手架现状）；价格由后台定价接口传入，
 * 库存绝不由请求体覆盖，只能通过库存调整接口变更。</p>
 */
public interface AdminCatalogService {

    /** 后台商品分页列表；keyword 模糊名称，status 可选筛选。 */
    PageResult<AdminProductView> listProducts(int page, int size, String keyword, String status);

    /** 后台编辑用商品详情，不限上下架状态，含全部 SKU 与图片。 */
    AdminCatalogViews.AdminProductDetail getProduct(long id);

    /** 同事务创建商品、首个 SKU（初始库存 0）与图片记录。 */
    ProductDetail createProduct(ProductCreate request);

    /** 更新商品元数据，不触及价格与库存。 */
    ProductDetail updateProduct(long id, ProductWrite request);

    /** 更新商品状态；转 ON_SALE 前校验至少存在一个有效 SKU。 */
    AdminStatusView updateStatus(long id, StatusUpdate request);

    /** 在指定商品下新增 SKU，初始库存 0。 */
    SkuView createSku(long productId, SkuWrite request);

    /** 更新 SKU 规格、价格与状态，不更新库存。 */
    SkuView updateSku(long skuId, SkuWrite request);

    /** 库存条件增减，不能为负；reason 记入应用审计日志。 */
    StockView adjustStock(long skuId, StockAdjustment request);

    /** 校验并保存商品图片，返回站点相对 URL。 */
    ImageView uploadImage(long productId, MultipartFile file);

    /** 替换指定图片内容，保留图片 id 与排序位置。 */
    ImageView replaceImage(long productId, long imageId, MultipartFile file);

    /** 删除指定图片并重排剩余图片；受管目录文件在事务提交后清理。 */
    void deleteImage(long productId, long imageId);

    /** 按完整图片 id 列表重排；第一项为封面。 */
    List<AdminCatalogViews.AdminImageView> reorderImages(long productId, ImageOrder request);

    /** 更新分类，防止父子环路。 */
    CategoryView updateCategory(long id, CategoryWrite request);

    /** 全部分类（含禁用），供后台维护下拉与列表使用。 */
    List<CategoryView> listCategoriesAdmin();

    /** 新增分类；父级存在且不构成环路，编码唯一。 */
    CategoryView createCategory(CategoryWrite request);
}
