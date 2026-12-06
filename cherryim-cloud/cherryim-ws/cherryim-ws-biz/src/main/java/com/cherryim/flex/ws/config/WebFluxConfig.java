package com.cherryim.flex.ws.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

@Configuration
@Import(org.springframework.boot.webflux.autoconfigure.WebFluxAutoConfiguration.class)
public class WebFluxConfig {
}