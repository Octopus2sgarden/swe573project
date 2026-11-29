package org.indigenouscrafts.platform.common;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.servers.Server;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Title and description shown at the top of Swagger UI (/api/swagger-ui.html).
 * springdoc builds the list of endpoints by itself from the @RestController classes.
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI platformOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Indigenous Crafts Platform API")
                        .version("0.2.0-beta")
                        .description("""
                                REST API of the Indigenous Crafts Platform (SWE 573).

                                **Authentication:** call `POST /api/auth/login` first. The server answers with an \
                                HttpOnly cookie (`access_token`); the browser sends it automatically with every \
                                \"Try it out\" request on this page. `POST /api/auth/logout` removes it.

                                Guests can use the GET endpoints for crafts, vocabularies, comments and profiles."""))
                // Relative server URL: "Try it out" calls the same host the page was loaded from.
                // Without this, springdoc may guess http:// behind our HTTPS proxy (Caddy → Nginx → backend).
                .addServersItem(new Server().url("/").description("This server"));
    }
}
