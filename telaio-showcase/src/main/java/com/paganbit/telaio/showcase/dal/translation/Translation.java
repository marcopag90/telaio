package com.paganbit.telaio.showcase.dal.translation;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * A translation, the entity of {@link TranslationDalService}, keyed by the composite {@link TranslationId}.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "translations")
public class Translation {

    @EmbeddedId
    private TranslationId id;

    @NotBlank
    @Column(nullable = false)
    private String value;
}
