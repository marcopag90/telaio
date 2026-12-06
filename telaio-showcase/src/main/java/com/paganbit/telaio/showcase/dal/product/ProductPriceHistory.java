package com.paganbit.telaio.showcase.dal.product;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * A price snapshot of a {@link Product}, written by {@link ProductDalService} in the transaction of each
 * create and update. Not exposed by any DAL.
 */
@Getter
@Setter
@NoArgsConstructor
@RequiredArgsConstructor
@Entity
@Table(name = "product_price_history")
public class ProductPriceHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NonNull
    @NotNull
    @Column(nullable = false)
    private Long productId;

    @NonNull
    @NotNull
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price;

    /**
     * Why the snapshot was taken: {@code INITIAL} on create, {@code UPDATE} on update.
     */
    @NonNull
    @NotNull
    @Column(nullable = false)
    private String reason;

    @NonNull
    @NotNull
    @Column(nullable = false)
    private LocalDateTime recordedAt;

}
