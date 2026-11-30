package com.paganbit.telaio.showcase.config;

import com.paganbit.telaio.rest.client.blocking.TelaioRestClientCustomizer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.support.BasicAuthenticationInterceptor;

/**
 * Telaio REST client configuration of the showcase: basic authentication on the {@code self} connection,
 * which points the application at its own DAL API.
 *
 * <p>The credentials default to the {@code user} account; {@code telaio.showcase.self-client.username} and
 * {@code telaio.showcase.self-client.password} override them.</p>
 */
@Configuration
public class TelaioRestClientConfig {

    @Bean
    TelaioRestClientCustomizer selfConnectionBasicAuth(
        @Value("${telaio.showcase.self-client.username:user}") String username,
        @Value("${telaio.showcase.self-client.password:user}") String password
    ) {
        return (connectionName, builder) -> {
            if ("self".equals(connectionName)) {
                builder.requestInterceptor(new BasicAuthenticationInterceptor(username, password));
            }
        };
    }
}
