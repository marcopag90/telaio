package com.paganbit.telaio.showcase.dal.product;

import com.paganbit.telaio.audit.annotation.DalAudit;
import com.paganbit.telaio.core.annotation.DalService;
import com.paganbit.telaio.jpa.JpaDal;
import com.paganbit.telaio.security.annotation.DalSecurity;
import lombok.RequiredArgsConstructor;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.ZoneId;

/**
 * DAL of {@link Product} with custom authorization, property-based RBAC, and lifecycle hooks.
 *
 * <p>{@link ProductAuthAdapter} restricts the writes, and {@link ProductRbacAdapter} filters the fields per
 * role. The hooks compute the margin and the profit, and record a {@link ProductPriceHistory} row in the
 * transaction of each create and update.</p>
 *
 * <p>Every operation is audited. A filter or sort on a property the principal cannot read is audited as
 * denied.</p>
 */
@DalService(name = "products")
@DalAudit
@DalSecurity(
    authAdapterClass = ProductAuthAdapter.class,
    rbacAdapterClass = ProductRbacAdapter.class
)
@RequiredArgsConstructor
public class ProductDalService extends JpaDal<Product, Long> {

    private final ProductPriceHistoryRepository priceHistoryRepository;

    @Override
    protected void finalizeBeforeCreate(Product product) {
        recomputeMargin(product);
    }

    @Override
    protected void finalizeBeforeUpdate(Product product) {
        recomputeMargin(product);
    }

    @Override
    protected void finalizeAfterCreate(Product product) {
        computeProfit(product);
        recordPrice(product, "INITIAL");
    }

    @Override
    protected void finalizeAfterUpdate(Product product) {
        computeProfit(product);
        recordPrice(product, "UPDATE");
    }

    @Override
    protected void finalizeAfterRead(Product product) {
        computeProfit(product);
    }

    @Override
    protected void finalizeAfterReadOne(Product product) {
        computeProfit(product);
    }

    /**
     * Derives the persistent {@code marginPercentage}, {@code (price - cost) / price * 100}, when the price is
     * positive; otherwise leaves it unchanged.
     */
    private void recomputeMargin(Product product) {
        BigDecimal price = product.getPrice();
        BigDecimal cost = product.getCostPrice();
        if (price.signum() > 0) {
            BigDecimal margin = price.subtract(cost)
                .divide(price, 4, RoundingMode.HALF_UP)
                .multiply(BigDecimal.valueOf(100))
                .setScale(2, RoundingMode.HALF_UP);
            product.setMarginPercentage(margin);
        }
    }

    /**
     * Populates the {@code @Transient} {@code profit} field ({@code price - costPrice}).
     */
    private void computeProfit(Product product) {
        BigDecimal price = product.getPrice();
        BigDecimal cost = product.getCostPrice();
        product.setProfit(price.subtract(cost));
    }

    /**
     * Persists a price snapshot in the same transaction as the triggering product write.
     */
    private void recordPrice(Product product, String reason) {
        ProductPriceHistory entry = new ProductPriceHistory(
            product.getId(),
            product.getPrice(),
            reason,
            LocalDateTime.now(ZoneId.systemDefault())
        );
        priceHistoryRepository.save(entry);
    }
}
