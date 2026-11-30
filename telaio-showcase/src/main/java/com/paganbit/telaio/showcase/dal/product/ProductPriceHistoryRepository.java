package com.paganbit.telaio.showcase.dal.product;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Repository of {@link ProductPriceHistory}.
 */
public interface ProductPriceHistoryRepository extends JpaRepository<ProductPriceHistory, Long> {
}
