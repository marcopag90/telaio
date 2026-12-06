package com.paganbit.telaio.showcase.it;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for the {@code bulletins} DAL: every role reads, and only {@code ADMIN} writes; the
 * other writes answer {@code 403}.
 */
class BulletinAuthorizationIT extends AbstractShowcaseIT {

    private static final String DAL = "bulletins";

    @Test
    void reads_areAllowedForEveryRole() {
        for (String user : new String[]{DEVELOPER, ADMIN, USER}) {
            assertThat(list(user, DAL, "size=100").getStatusCode())
                .as("read allowed for %s", user)
                .isEqualTo(HttpStatus.OK);
        }
    }

    @Test
    void create_asAdmin_succeeds() {
        String createBody = body(Map.of(
            "title", "Maintenance tonight",
            "message", "Expect a short outage around 02:00 UTC."
        ));
        assertThat(create(ADMIN, DAL, createBody).getStatusCode())
            .as("ADMIN may create a bulletin")
            .isEqualTo(HttpStatus.CREATED);
    }

    @Test
    void writes_asNonAdmin_return403() {
        String createBody = body(Map.of(
            "title", "Should never persist",
            "message", "Only ADMIN may post bulletins."
        ));
        for (String user : new String[]{DEVELOPER, USER}) {
            assertThat(create(user, DAL, createBody).getStatusCode())
                .as("create denied for %s", user).isEqualTo(HttpStatus.FORBIDDEN);
            assertThat(patch(user, DAL, 1L, body(Map.of("title", "x"))).getStatusCode())
                .as("update denied for %s", user).isEqualTo(HttpStatus.FORBIDDEN);
            assertThat(delete(user, DAL, 1L).getStatusCode())
                .as("delete denied for %s", user).isEqualTo(HttpStatus.FORBIDDEN);
        }
    }
}
