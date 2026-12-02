package cn.edu.qhucraft.catalog.web;

import cn.edu.qhucraft.catalog.persistence.StorefrontRankingReader;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

@Controller
public class StorefrontExtrasController {
    private final ObjectProvider<StorefrontRankingReader> rankings;

    public StorefrontExtrasController(ObjectProvider<StorefrontRankingReader> rankings) {
        this.rankings = rankings;
    }

    @GetMapping("/products/design-studio")
    public String studio() {
        return "catalog/design-studio";
    }

    @GetMapping("/products/rankings")
    public String rankings(@RequestParam(defaultValue = "false") boolean demo, Model model) {
        var reader = rankings.getIfAvailable();
        model.addAttribute("rankings", reader == null ? new StorefrontRankingReader.Rankings(List.of(), List.of(), false, false) : reader.read(demo));
        return "catalog/rankings";
    }
}
