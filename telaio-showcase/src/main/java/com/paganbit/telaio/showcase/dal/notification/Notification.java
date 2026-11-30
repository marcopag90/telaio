package com.paganbit.telaio.showcase.dal.notification;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/**
 * A notification, the entity of {@link NotificationDalService}, stored in MongoDB. The identifier is a string,
 * generated when unset; {@link Version} enables optimistic locking.
 */
@Getter
@Setter
@NoArgsConstructor
@Document(collection = "notifications")
public class Notification {

    @Id
    private String id;

    @NotBlank
    private String recipient;

    @NotBlank
    private String subject;

    @NotBlank
    private String message;

    @NotNull
    private NotificationChannel channel;

    private Instant createdAt;

    @Version
    private Long version;
}
