package cn.edu.qhucraft.catalog.web;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Path;

/**
 * 将后台上传的商品图片从受控运行目录映射到站点 /media/** 路径。
 * 图片只存站点相对 URL，不暴露本机绝对路径；运行目录已被 gitignore。
 */
@Configuration
public class MediaResourceConfig implements WebMvcConfigurer {

    @Value("${catalog.media.root:runtime/media}")
    private String mediaRoot;

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        String location = Path.of(mediaRoot).toAbsolutePath().normalize().toUri().toString();
        if (!location.endsWith("/")) {
            location = location + "/";
        }
        registry.addResourceHandler("/media/**").addResourceLocations(location);
    }
}
