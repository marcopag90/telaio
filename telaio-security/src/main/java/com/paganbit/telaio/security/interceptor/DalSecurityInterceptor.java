package com.paganbit.telaio.security.interceptor;

import com.paganbit.telaio.core.adapter.DalOperation;
import com.paganbit.telaio.core.adapter.DalOperationAdapter;
import com.paganbit.telaio.core.adapter.DalOperationType;
import com.paganbit.telaio.core.exception.DalFilterFieldNotReadableException;
import com.paganbit.telaio.core.exception.DalSortFieldNotReadableException;
import com.paganbit.telaio.core.filter.FilterNodes;
import com.paganbit.telaio.security.DalSecurityContextHelper;
import com.paganbit.telaio.security.adapter.DalAuthAdapter;
import com.paganbit.telaio.security.adapter.DalRbacAdapter;
import com.paganbit.telaio.security.exception.DalAccessDeniedException;
import com.paganbit.telaio.security.exception.DalAccessDeniedMessageResolver;
import com.turkraft.springfilter.parser.node.FieldNode;
import com.turkraft.springfilter.parser.node.FilterNode;
import org.aopalliance.intercept.MethodInterceptor;
import org.aopalliance.intercept.MethodInvocation;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.Authentication;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Applies the authorization and RBAC policy of a DAL to its operation adapter.
 *
 * <p>Each operation is identified by its {@link DalOperation} annotation and goes through, in order:</p>
 * <ol>
 *   <li>authorization by the {@link DalAuthAdapter}, denied with a {@link DalAccessDeniedException};</li>
 *   <li>for a read, a {@link DalRbacAdapter#canFilterOn} check on every property the filter references,
 *       denied with a {@link DalFilterFieldNotReadableException}, and on every {@link Sort.Order}
 *       property, denied with a {@link DalSortFieldNotReadableException};</li>
 *   <li>input and output filtering by the {@link DalRbacAdapter}.</li>
 * </ol>
 *
 * <p>A denied property that does not exist on the entity is not reported here; the read rejects it
 * as a validation failure. A method without {@link DalOperation} passes through unchanged, except on a
 * {@link DalOperationAdapter}, where it is rejected with an {@link IllegalStateException}. The
 * {@link Authentication} is read from the current Spring Security context.</p>
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
@SuppressWarnings({"unchecked", "rawtypes"})
public class DalSecurityInterceptor implements MethodInterceptor {

    private final String dalName;
    private final DalAuthAdapter authAdapter;
    private final DalRbacAdapter rbacAdapter;
    private final DalAccessDeniedMessageResolver messageResolver;
    private final Predicate<String> entityFieldExists;

    /**
     * Creates the interceptor of one DAL.
     *
     * @param dalName           the name of the DAL
     * @param authAdapter       the adapter authorizing each operation
     * @param rbacAdapter       the adapter filtering payloads, results, filters, and sorts
     * @param messageResolver   the resolver of the denial messages
     * @param entityFieldExists tells whether a property path exists on the entity
     */
    public DalSecurityInterceptor(
        String dalName,
        DalAuthAdapter authAdapter,
        DalRbacAdapter rbacAdapter,
        DalAccessDeniedMessageResolver messageResolver,
        Predicate<String> entityFieldExists
    ) {
        this.dalName = dalName;
        this.authAdapter = authAdapter;
        this.rbacAdapter = rbacAdapter;
        this.messageResolver = messageResolver;
        this.entityFieldExists = entityFieldExists;
    }

    @Override
    public Object invoke(MethodInvocation invocation) throws Throwable {
        DalOperation op = invocation.getMethod().getAnnotation(DalOperation.class);
        if (op == null) {
            if (DalOperationAdapter.class.isAssignableFrom(invocation.getMethod().getDeclaringClass())) {
                throw new IllegalStateException(
                    "Method '" + invocation.getMethod().getName() + "' on DalOperationAdapter " +
                        "is missing @DalOperation: add the annotation so the security interceptor can apply");
            }
            return invocation.proceed();
        }

        Authentication auth = DalSecurityContextHelper.getCurrentAuthentication();
        Object[] args = invocation.getArguments();

        return switch (op.value()) {
            case CREATE -> {
                require(authAdapter.authorizeCreate(auth), messageResolver.forCreate(dalName));
                args[0] = rbacAdapter.filterInput(DalOperationType.CREATE, (Map<String, Object>) args[0], auth);
                yield rbacAdapter.filterOutput(DalOperationType.CREATE, invocation.proceed(), auth);
            }
            case READ -> {
                require(authAdapter.authorizeRead(auth), messageResolver.forRead(dalName));
                requireReadableFilterFields((FilterNode) args[0], auth);
                requireReadableSortProperties((Pageable) args[1], auth);
                Page page = Objects.requireNonNull((Page) invocation.proceed());
                yield page.map(dto -> rbacAdapter.filterOutput(DalOperationType.READ, dto, auth));
            }
            case READ_ONE -> {
                Object id = args[0];
                require(authAdapter.authorizeReadOne(auth, id), messageResolver.forReadOne(dalName, id));
                yield rbacAdapter.filterOutput(DalOperationType.READ_ONE, invocation.proceed(), auth);
            }
            case UPDATE -> {
                Object id = args[0];
                require(authAdapter.authorizeUpdate(auth, id), messageResolver.forUpdate(dalName, id));
                args[1] = rbacAdapter.filterInput(DalOperationType.UPDATE, (Map<String, Object>) args[1], auth);
                Optional<Object> updated = Objects.requireNonNull((Optional<Object>) invocation.proceed());
                yield updated.map(dto -> rbacAdapter.filterOutput(DalOperationType.UPDATE, dto, auth));
            }
            case DELETE -> {
                Object id = args[0];
                require(authAdapter.authorizeDelete(auth, id), messageResolver.forDelete(dalName, id));
                yield invocation.proceed();
            }
        };
    }

    private static void require(boolean authorized, String message) {
        if (!authorized) {
            throw new DalAccessDeniedException(message);
        }
    }

    /**
     * Rejects a filter that references a property the principal may not read and that exists on the
     * entity.
     */
    private void requireReadableFilterFields(@Nullable FilterNode filter, Authentication auth) {
        if (filter == null) {
            return;
        }
        for (FieldNode field : FilterNodes.fieldNodes(filter)) {
            if (!rbacAdapter.canFilterOn(field.getName(), auth) && entityFieldExists.test(field.getName())) {
                throw new DalFilterFieldNotReadableException(field.getName());
            }
        }
    }

    /**
     * Rejects a sort that references a property the principal may not read and that exists on the
     * entity.
     */
    private void requireReadableSortProperties(@Nullable Pageable pageable, Authentication auth) {
        if (pageable == null) {
            return;
        }
        for (Sort.Order order : pageable.getSort()) {
            if (!rbacAdapter.canFilterOn(order.getProperty(), auth) && entityFieldExists.test(order.getProperty())) {
                throw new DalSortFieldNotReadableException(order.getProperty());
            }
        }
    }
}
