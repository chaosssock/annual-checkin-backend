package com.annual.checkin.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Path;
import java.nio.file.Paths;

/** 把本地头像目录暴露为 /avatars/**，供前端与大屏加载。 */
@Slf4j
@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Value("${app.avatar.dir:./data/avatars}")
    private String dir;

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        Path base = Paths.get(dir).toAbsolutePath().normalize();
        String location = base.toUri().toString();
        registry.addResourceHandler("/avatars/**").addResourceLocations(location);
        log.info("头像静态资源映射: /avatars/** -> {}", location);
    }
}
