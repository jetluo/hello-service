package com.example.hello.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** 仅映射登录相关静态页，保持 add-mappings=false 以让未知路径仍走 404 problem+json。 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/login.html", "/index.html", "/favicon.ico")
                .addResourceLocations("classpath:/static/");
    }
}
