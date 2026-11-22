package com.paganbit.telaio.core.beans.registration;

import com.paganbit.telaio.core.Dal;
import com.paganbit.telaio.core.annotation.DalService;
import com.paganbit.telaio.core.interceptor.DalInterceptionContext;
import com.paganbit.telaio.core.interceptor.DalInterceptorProvider;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.core.annotation.AnnotationAwareOrderComparator;
import org.springframework.core.annotation.AnnotationUtils;
import org.springframework.util.ClassUtils;

import java.util.List;
import java.util.Objects;

/**
 * Wraps every {@link DalService}-annotated {@link Dal} bean in a proxy carrying the interceptors of the
 * {@link DalInterceptorProvider} beans.
 *
 * <p>When no provider contributes an interceptor, the bean is returned unchanged.
 * The proxy is class-based, and self-invocations inside the DAL bypass the interceptors.</p>
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
public class DalInterceptionBeanPostProcessor implements BeanPostProcessor {

    private static final Logger log = LoggerFactory.getLogger(DalInterceptionBeanPostProcessor.class);

    private final ObjectProvider<DalInterceptorProvider> interceptorProviders;

    private @Nullable List<DalInterceptorProvider> resolvedProviders;

    /**
     * Creates the post-processor.
     *
     * @param interceptorProviders the providers whose interceptors are woven around each DAL bean
     */
    public DalInterceptionBeanPostProcessor(ObjectProvider<DalInterceptorProvider> interceptorProviders) {
        this.interceptorProviders = interceptorProviders;
    }

    @Override
    @SuppressWarnings("unchecked")
    public Object postProcessAfterInitialization(Object bean, String beanName) throws BeansException {
        if (!(bean instanceof Dal<?, ?>)) {
            return bean;
        }
        final var dalBeanClass = (Class<? extends Dal<?, ?>>) ClassUtils.getUserClass(bean.getClass());
        final var definition = AnnotationUtils.findAnnotation(dalBeanClass, DalService.class);
        if (definition == null) {
            return bean;
        }

        final var context = DalInterceptionContext.of(DalServiceDefinitions.entryOf(definition, dalBeanClass));
        final var interceptors = providers().stream()
            .map(provider -> provider.getInterceptor(context))
            .filter(Objects::nonNull)
            .toList();
        if (interceptors.isEmpty()) {
            return bean;
        }

        log.debug("Applying {} DAL interceptor(s) to bean: {}", interceptors.size(), beanName);
        ProxyFactory proxyFactory = new ProxyFactory(bean);
        proxyFactory.setProxyTargetClass(true);
        interceptors.forEach(proxyFactory::addAdvice);
        return proxyFactory.getProxy(dalBeanClass.getClassLoader());
    }

    private List<DalInterceptorProvider> providers() {
        /*
         Resolved lazily on the first Dal bean, so provider beans are not forced to initialize
         during BeanPostProcessor registration.
         */
        if (resolvedProviders == null) {
            resolvedProviders = interceptorProviders.stream()
                .sorted(AnnotationAwareOrderComparator.INSTANCE)
                .toList();
        }
        return resolvedProviders;
    }
}
