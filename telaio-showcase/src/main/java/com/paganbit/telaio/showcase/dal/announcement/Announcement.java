package com.paganbit.telaio.showcase.dal.announcement;

import com.turkraft.springfilter.typesafe.Filterable;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.jspecify.annotations.Nullable;

import java.time.LocalDateTime;

/**
 * An announcement, the entity of {@link AnnouncementDalService}. {@code @Filterable} generates its type-safe
 * filter builder, {@code AnnouncementFilter}.
 */
@Getter
@Setter
@NoArgsConstructor
@Filterable
@Entity
@Table(name = "announcements")
public class Announcement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    @Column(nullable = false)
    private String title;

    @NotBlank
    @Column(columnDefinition = "TEXT", nullable = false)
    private String message;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AnnouncementType type;

    @Column
    private LocalDateTime publishedAt;

    @Column
    private @Nullable LocalDateTime expiresAt;
}
