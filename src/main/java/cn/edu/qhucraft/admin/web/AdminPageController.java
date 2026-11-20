package cn.edu.qhucraft.admin.web;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import java.util.List;

/**
 * Development module workspaces only. Not finished shopping/admin screens.
 * /admin/products belongs to WRH and must not be mapped here.
 */
@Controller
@RequestMapping("/admin")
public class AdminPageController {

    @GetMapping
    public String dashboard(Model model) {
        return module(model, "后台工作台",
                List.of("订单管理", "自取点管理", "取货码核销"),
                List.of("GET /api/v1/admin/orders", "GET /api/v1/admin/pickup-points"));
    }

    @GetMapping("/orders")
    public String orders(Model model) {
        return module(model, "订单管理",
                List.of("订单列表", "标记待取", "取消订单"),
                List.of("GET /api/v1/admin/orders", "POST /api/v1/admin/orders/{orderNo}/ready",
                        "POST /api/v1/admin/orders/{orderNo}/cancel"));
    }

    @GetMapping("/pickup-points")
    public String pickupPoints(Model model) {
        return module(model, "自取点管理",
                List.of("自取点列表", "新建/更新自取点", "预约时段管理"),
                List.of("GET /api/v1/admin/pickup-points", "POST /api/v1/admin/pickup-points",
                        "PUT /api/v1/admin/pickup-points/{id}", "POST /api/v1/admin/pickup-points/{id}/slots",
                        "PATCH /api/v1/admin/pickup-slots/{id}"));
    }

    @GetMapping("/verify")
    public String verify(Model model) {
        return module(model, "取货码核销",
                List.of("输入取货码", "核销确认"),
                List.of("POST /api/v1/admin/pickup/verify"));
    }

    private String module(Model model, String title, List<String> features, List<String> endpoints) {
        model.addAttribute("title", title);
        model.addAttribute("owner", "MZC");
        model.addAttribute("features", features);
        model.addAttribute("endpoints", endpoints);
        return "module";
    }
}
