package cn.edu.qhucraft.web;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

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

    @ModelAttribute("trialMode")
    public boolean trialMode() {
        return environment.matchesProfiles("trial");
    }

    @GetMapping("/")
    public String index(HttpServletRequest request, Model model) {
        boolean manager = request.isUserInRole("ADMIN");
        model.addAttribute("manager", manager);
        model.addAttribute("operator", manager || request.isUserInRole("STAFF"));
        model.addAttribute("member", request.isUserInRole("MEMBER"));
        model.addAttribute("signedIn", request.getUserPrincipal() != null);
        return "index";
    }

    @GetMapping("/login")
    public String login(@RequestParam(required = false) String next,
                        @RequestParam(required = false) Long productId, Model model) {
        model.addAttribute("title", "登录");
        String afterLogin = "checkout".equals(next) ? "/checkout" : null;
        if (afterLogin == null && productId != null && productId > 0) {
            afterLogin = "/products/" + productId;
        }
        model.addAttribute("afterLogin", afterLogin);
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
