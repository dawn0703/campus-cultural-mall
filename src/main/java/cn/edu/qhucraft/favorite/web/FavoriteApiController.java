package cn.edu.qhucraft.favorite.web;

import cn.edu.qhucraft.common.ApiResponse;
import cn.edu.qhucraft.common.NotImplementedFeature;
import cn.edu.qhucraft.common.PageResult;
import cn.edu.qhucraft.common.security.CurrentSession;
import cn.edu.qhucraft.favorite.application.FavoriteDtos.FavoriteProductView;
import cn.edu.qhucraft.favorite.application.FavoriteService;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Member favorites API。mysql profile 下由 FavoriteService 提供真实能力；
 * scaffold 模式无 Service Bean，兜底返回 501 占位。身份取自服务端会话。
 */
@RestController
@RequestMapping("/api/v1/favorites")
public class FavoriteApiController {

    private static final String OWNER = "WRH";

    private final ObjectProvider<FavoriteService> serviceProvider;

    public FavoriteApiController(ObjectProvider<FavoriteService> serviceProvider) {
        this.serviceProvider = serviceProvider;
    }

    private FavoriteService service() {
        FavoriteService service = serviceProvider.getIfAvailable();
        if (service == null) {
            throw new NotImplementedFeature(OWNER, "收藏");
        }
        return service;
    }

    @GetMapping
    public ApiResponse<PageResult<FavoriteProductView>> list(@RequestParam(defaultValue = "1") int page,
                                                            @RequestParam(defaultValue = "12") int size) {
        FavoriteService service = service();
        long userId = CurrentSession.require().id();
        return ApiResponse.ok(service.list(userId, page, size));
    }

    @PutMapping("/{productId}")
    public ApiResponse<Void> add(@PathVariable long productId) {
        FavoriteService service = service();
        long userId = CurrentSession.require().id();
        service.add(userId, productId);
        return ApiResponse.ok(null);
    }

    @DeleteMapping("/{productId}")
    public ApiResponse<Void> remove(@PathVariable long productId) {
        FavoriteService service = service();
        long userId = CurrentSession.require().id();
        service.remove(userId, productId);
        return ApiResponse.ok(null);
    }
}
