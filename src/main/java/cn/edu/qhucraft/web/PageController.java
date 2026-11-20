package cn.edu.qhucraft.web;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.List;

/**
 * Only core-owned pages. /products, /cart, /favorites, /admin are owned by
 * other modules and intentionally not mapped here.
 */
@Controller
public class PageController {

    @GetMapping("/")
    public String index(Model model) {
        model.addAttribute("title", "青海大学文创自提商城 · 开发协作框架");
        return "index";
    }

    @GetMapping("/login")
    public String login(Model model) {
        return module(model, "登录", "Zhang", List.of("账号密码登录（待实现）", "会话建立（待实现）"));
    }

    @GetMapping("/register")
    public String register(Model model) {
        return module(model, "注册", "Zhang", List.of("用户注册（待实现）", "密码加密存储（待实现）"));
    }

    @GetMapping("/checkout")
    public String checkout(Model model) {
        return module(model, "结算", "Zhang", List.of("创建订单（待实现）", "选择取货时段（待实现）"));
    }

    @GetMapping("/orders")
    public String orders(Model model) {
        return module(model, "我的订单", "Zhang", List.of("订单列表（待实现）", "取消订单（待实现）"));
    }

    @GetMapping("/orders/{orderNo}")
    public String orderDetail(@PathVariable String orderNo, Model model) {
        return module(model, "订单详情", "Zhang", List.of("订单详情（待实现）", "改约取货时段（待实现）"));
    }

    private String module(Model model, String title, String owner, List<String> features) {
        model.addAttribute("title", title);
        model.addAttribute("owner", owner);
        model.addAttribute("features", features);
        return "module";
    }
}
