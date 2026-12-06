package com.paganbit.telaio.showcase.dal.translation;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.*;

import java.io.Serializable;

/**
 * The composite identifier of a {@link Translation}: a message key and a locale.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode
@Embeddable
public class TranslationId implements Serializable {

    @Column(nullable = false)
    private String messageKey;

    @Column(nullable = false)
    private String locale;
}
