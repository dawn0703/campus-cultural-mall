package cn.edu.qhucraft.favorite.web;

import cn.edu.qhucraft.catalog.application.CatalogDtos.ProductSummary;
import cn.edu.qhucraft.common.ApiResponse;
import cn.edu.qhucraft.common.NotImplementedFeature;
import cn.edu.qhucraft.common.PageResult;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Member favorites API. All endpoints deferred to owner WRH.
 */
@RestController
@RequestMapping("/api/v1/favorites")
public class FavoriteApiController {

    private static final String OWNER = "WRH";

    @GetMapping
    public ApiResponse<PageResult<ProductSummary>> list(@RequestParam(defaultValue = "1") int page,
                                                        @RequestParam(defaultValue = "12") int size) {
        // TODO WRH: resolve current user from session; pageable validation (max 100).
        throw new NotImplementedFeature(OWNER, "收藏列表");
    }

    @PutMapping("/{productId}")
    public ApiResponse<Void> add(@PathVariable long productId) {
        // TODO WRH: idempotent add; verify product exists and is active.
        throw new NotImplementedFeature(OWNER, "添加收藏");
    }

    @DeleteMapping("/{productId}")
    public ApiResponse<Void> remove(@PathVariable long productId) {
        // TODO WRH: verify favorite belongs to current user before delete.
        throw new NotImplementedFeature(OWNER, "取消收藏");
    }
}
