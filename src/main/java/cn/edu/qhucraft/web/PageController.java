package cn.edu.qhucraft.web;

import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Only core-owned pages. /products, /cart, /favorites, /admin are owned by
 * other modules and intentionally not mapped here.
 */
@Controller
public class PageController {

    private final Environment environment;

    public PageController(Environment environment) {
        this.environment = environment;
    }

    @ModelAttribute("databaseMode")
    public boolean databaseMode() {
        return environment.acceptsProfiles(Profiles.of("mysql"));
    }

    @GetMapping("/")
    public String index(Model model) {
        model.addAttribute("title", "青海大学文创自提商城 · 开发协作框架");
        return "index";
    }

    @GetMapping("/login")
    public String login(Model model) {
        model.addAttribute("title", "登录");
        return "auth/login";
    }

    @GetMapping("/register")
    public String register(Model model) {
        model.addAttribute("title", "注册");
        return "auth/register";
    }

    @GetMapping("/checkout")
    public String checkout(Model model) {
        model.addAttribute("title", "结算");
        return "order/checkout";
    }

    @GetMapping("/orders")
    public String orders(Model model) {
        model.addAttribute("title", "我的订单");
        return "order/list";
    }

    @GetMapping("/orders/{orderNo}")
    public String orderDetail(@PathVariable String orderNo, Model model) {
        model.addAttribute("title", "订单详情");
        model.addAttribute("orderNo", orderNo);
        return "order/detail";
    }
}
