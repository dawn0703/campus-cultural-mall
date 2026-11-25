package cn.edu.qhucraft.admin.web;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

/**
 * Development module workspaces only. Not finished shopping/admin screens.
 * /admin/products belongs to WRH and must not be mapped here.
 */
@Controller
@RequestMapping("/admin")
public class AdminPageController {

    @GetMapping
    public String dashboard(Model model) {
        return "admin/dashboard";
    }

    @GetMapping("/orders")
    public String orders(Model model) {
        return "admin/orders";
    }

    @GetMapping("/pickup-points")
    public String pickupPoints(Model model) {
        return "admin/pickup";
    }

    @GetMapping("/verify")
    public String verify(Model model) {
        return "admin/verify";
    }

}
