package com.paganbit.telaio.showcase.controller;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Unit tests for {@link SwaggerController}: the redirect to Swagger UI.
 */
class SwaggerControllerTest {

    private static final SwaggerController controller = new SwaggerController();

    @Test
    void swagger_returnsTheRedirectToSwaggerUi() {
        assertEquals("redirect:/swagger-ui/index.html", controller.swagger());
    }
}