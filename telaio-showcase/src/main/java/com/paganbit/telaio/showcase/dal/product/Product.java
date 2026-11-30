package com.paganbit.telaio.showcase.dal.product;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * A product, the entity of {@link ProductDalService}. {@code costPrice} and {@code internalSku} carry JSON
 * names of their own; {@link #marginPercentage} and {@link #profit} are computed by the DAL.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "products")
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    @Column(nullable = false)
    private String name;

    @Column(columnDefinition = "TEXT")
    private String description;

    @NotNull
    @DecimalMin(value = "0.00", inclusive = false)
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price;

    @NotNull
    @DecimalMin("0.00")
    @Column(nullable = false, precision = 10, scale = 2)
    @JsonProperty("cost_price")
    private BigDecimal costPrice;

    /**
     * The profit margin, as a percentage of the price. Computed on create and update; never read from the
     * request.
     */
    @DecimalMin("0.00")
    @DecimalMax("100.00")
    @Column(precision = 5, scale = 2)
    private BigDecimal marginPercentage;

    @NotBlank
    @Column(nullable = false, unique = true)
    private String sku;

    @Column(unique = true)
    @JsonProperty("internal_sku")
    private String internalSku;

    @Column
    private String category;

    @NotNull
    @Column(nullable = false)
    private Boolean available = true;

    /**
     * The absolute profit, {@code price - costPrice}. Not persisted; computed after every read and write.
     */
    @Transient
    @JsonProperty("profit")
    private BigDecimal profit;
}
