package com.cherryim.flex.base.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * 单体部署兼容过滤器：客户端沿用微服务网关风格路径（oauth/... im/... system/... ai/...），
 * 单体模式下所有控制器在同一应用，这里剥离服务前缀后再转发。
 */
@Configuration
public class MonolithPrefixStripFilter {

    private static final String[] PREFIXES = {"/oauth/", "/im/", "/system/", "/ai/"};

    @Bean
    public FilterRegistrationBean<OncePerRequestFilter> monolithPrefixStrip() {
        FilterRegistrationBean<OncePerRequestFilter> reg = new FilterRegistrationBean<>();
        reg.setFilter(new OncePerRequestFilter() {
            @Override
            protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
                    throws ServletException, IOException {
                String uri = request.getRequestURI();
                for (String p : PREFIXES) {
                    if (uri.startsWith(p)) {
                        final String newUri = uri.substring(p.length() - 1);
                        chain.doFilter(new HttpServletRequestWrapper(request) {
                            @Override
                            public String getRequestURI() {
                                return newUri;
                            }

                            @Override
                            public String getServletPath() {
                                return newUri;
                            }
                        }, response);
                        return;
                    }
                }
                chain.doFilter(request, response);
            }
        });
        reg.addUrlPatterns("/*");
        reg.setOrder(Ordered.HIGHEST_PRECEDENCE);
        return reg;
    }
}
