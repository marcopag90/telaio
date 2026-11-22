package com.paganbit.telaio.core.beans.registration;

import com.paganbit.telaio.core.Dal;
import com.paganbit.telaio.core.annotation.DalService;
import com.paganbit.telaio.core.exception.DalDefinitionException;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;

/**
 * Rejects a {@link Dal} bean that lacks the {@link DalService} annotation.
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
public class DalFactoryPostProcessor implements BeanFactoryPostProcessor {

    /**
     * {@inheritDoc}
     *
     * @throws DalDefinitionException if a {@link Dal} bean lacks the {@link DalService} annotation
     */
    @Override
    public void postProcessBeanFactory(ConfigurableListableBeanFactory beanFactory) throws BeansException {
        String[] beanNamesForType = beanFactory.getBeanNamesForType(Dal.class);
        for (String beanName : beanNamesForType) {
            DalService annotation = beanFactory.findAnnotationOnBean(beanName, DalService.class);
            if (annotation == null) {
                throw new DalDefinitionException("Missing %s annotation on bean [%s]"
                    .formatted(DalService.class.getName(), beanName)
                );
            }
        }
    }
}
