package com.paganbit.telaio.showcase.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Redirects the root path to Swagger UI.
 */
@Controller
public class SwaggerController {

    /**
     * Redirects to Swagger UI.
     *
     * @return the redirect to the Swagger UI page
     */
    @GetMapping
    public String swagger() {
        return "redirect:/swagger-ui/index.html";
    }
}
