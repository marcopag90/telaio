package com.paganbit.telaio.showcase.dal.product;

import com.paganbit.telaio.security.adapter.PropertyBasedDalRbacAdapter;
import com.paganbit.telaio.showcase.role.UserRole;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;

import static com.paganbit.telaio.introspection.PropertyNameResolver.propertyName;

/**
 * {@link PropertyBasedDalRbacAdapter} of {@link Product}: the readable and writable properties of each role,
 * by Java property name. The computed {@code marginPercentage} and {@code profit} are never writable.
 */
@Component
public class ProductRbacAdapter extends PropertyBasedDalRbacAdapter<Product> {

    @Override
    protected Map<GrantedAuthority, Set<String>> readableFieldsByRole() {
        return Map.of(
            UserRole.DEVELOPER, Set.of(
                propertyName(Product::getId),
                propertyName(Product::getName),
                propertyName(Product::getDescription),
                propertyName(Product::getPrice),
                propertyName(Product::getCostPrice),
                propertyName(Product::getMarginPercentage),
                propertyName(Product::getProfit),
                propertyName(Product::getSku),
                propertyName(Product::getInternalSku),
                propertyName(Product::getCategory),
                propertyName(Product::getAvailable)
            ),
            UserRole.ADMIN, Set.of(
                propertyName(Product::getId),
                propertyName(Product::getName),
                propertyName(Product::getDescription),
                propertyName(Product::getPrice),
                propertyName(Product::getSku),
                propertyName(Product::getCategory),
                propertyName(Product::getAvailable)
            ),
            UserRole.USER, Set.of(
                propertyName(Product::getId),
                propertyName(Product::getName),
                propertyName(Product::getDescription),
                propertyName(Product::getPrice),
                propertyName(Product::getSku),
                propertyName(Product::getCategory),
                propertyName(Product::getAvailable)
            )
        );
    }

    @Override
    protected Map<GrantedAuthority, Set<String>> writableFieldsByRole() {
        return Map.of(
            UserRole.DEVELOPER, Set.of(
                propertyName(Product::getName),
                propertyName(Product::getDescription),
                propertyName(Product::getPrice),
                propertyName(Product::getCostPrice),
                propertyName(Product::getSku),
                propertyName(Product::getInternalSku),
                propertyName(Product::getCategory),
                propertyName(Product::getAvailable)
            ),
            UserRole.ADMIN, Set.of(
                propertyName(Product::getName),
                propertyName(Product::getDescription),
                propertyName(Product::getPrice),
                propertyName(Product::getSku),
                propertyName(Product::getCategory),
                propertyName(Product::getAvailable)
            )
        );
    }
}
