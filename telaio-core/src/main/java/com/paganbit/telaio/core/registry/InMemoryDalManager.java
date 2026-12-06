package com.paganbit.telaio.core.registry;

import com.paganbit.telaio.core.Dal;
import com.paganbit.telaio.core.exception.DalNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.BeanNotOfRequiredTypeException;
import org.springframework.beans.factory.ListableBeanFactory;
import org.springframework.beans.factory.NoSuchBeanDefinitionException;

import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory, thread-safe {@link DalManager} that resolves beans through the Spring bean factory.
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
public class InMemoryDalManager implements DalManager {

    private static final Logger log = LoggerFactory.getLogger(InMemoryDalManager.class);

    private final Map<String, DalDefinitionEntry> entries = new ConcurrentHashMap<>();
    private final ListableBeanFactory beanFactory;

    /**
     * Creates the manager.
     *
     * @param beanFactory the bean factory DAL and adapter beans are resolved from
     */
    public InMemoryDalManager(ListableBeanFactory beanFactory) {
        this.beanFactory = beanFactory;
    }

    /**
     * {@inheritDoc}
     *
     * <p>A later definition with the same name is ignored.</p>
     */
    @Override
    public void register(DalDefinitionEntry definition) {
        String name = definition.name();
        entries.putIfAbsent(name, definition);
    }

    @Override
    public Dal<?, ?> getServiceByName(String name) {
        try {
            return beanFactory.getBean(name, Dal.class);
        } catch (NoSuchBeanDefinitionException | BeanNotOfRequiredTypeException ex) {
            throw new DalNotFoundException(name);
        }
    }

    @Override
    public DalDefinitionEntry getDefinitionByName(String name) {
        DalDefinitionEntry definition = entries.get(name);
        if (definition == null) {
            throw new DalNotFoundException(name);
        }
        return definition;
    }

    @Override
    public Collection<DalDefinitionEntry> getAllDefinitions() {
        return Collections.unmodifiableCollection(entries.values());
    }

    /**
     * {@inheritDoc}
     *
     * <p>Returns the unique bean of the given type or, when several exist, the one whose class is
     * exactly {@code adapterClass}.</p>
     */
    @Override
    @SuppressWarnings("unchecked")
    public <T> T getAdapter(Class<? extends T> adapterClass) {
        try {
            // Search the bean by class
            return beanFactory.getBean(adapterClass);
        } catch (Exception ex) {
            // Find the exact match, not subclasses
            return beanFactory.getBeansOfType((Class<T>) adapterClass)
                .entrySet()
                .stream()
                .filter(entry -> entry.getValue().getClass().equals(adapterClass))
                .findFirst()
                .map(entry -> {
                    if (log.isDebugEnabled()) {
                        log.debug("Resolved adapter bean '{}' for class '{}'", entry.getKey(), adapterClass.getName());
                    }
                    return entry.getValue();
                })
                .orElseThrow(() -> new IllegalStateException(
                    "No exact bean match found for adapter class: " + adapterClass.getName() +
                        ". Did you forget to declare your adapter as a Spring bean?"
                ));
        }
    }
}
