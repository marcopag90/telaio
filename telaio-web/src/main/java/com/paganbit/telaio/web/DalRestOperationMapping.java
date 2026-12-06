package com.paganbit.telaio.web;

import com.paganbit.telaio.core.adapter.DalOperationType;
import com.paganbit.telaio.rest.contract.v1.DalApiV1;
import org.springframework.http.HttpMethod;

import java.util.*;

/**
 * The URI and the HTTP method of each DAL operation on {@code /dal/v1}.
 *
 * <p>The collection URI serves {@code CREATE} and {@code READ}. The item URI serves {@code READ_ONE},
 * {@code UPDATE}, and {@code DELETE}.</p>
 *
 * @author Marco Pagan
 * @since 3.0.0
 */
public final class DalRestOperationMapping {

    /**
     * The collection URI template, relative to {@link DalApiV1#BASE_PATH}.
     */
    public static final String COLLECTION_PATH = "{" + DalApiV1.PATH_VARIABLE_DAL_NAME + "}";

    /**
     * The item URI template, relative to {@link DalApiV1#BASE_PATH}.
     */
    public static final String ITEM_PATH = COLLECTION_PATH + "/{" + DalApiV1.PATH_VARIABLE_ID + "}";

    /**
     * The operations served by the collection URI.
     */
    public static final Set<DalOperationType> COLLECTION_OPERATIONS =
        Collections.unmodifiableSet(EnumSet.of(DalOperationType.CREATE, DalOperationType.READ));

    /**
     * The operations served by the item URI.
     */
    public static final Set<DalOperationType> ITEM_OPERATIONS = Collections.unmodifiableSet(
        EnumSet.of(DalOperationType.READ_ONE, DalOperationType.UPDATE, DalOperationType.DELETE));

    private static final Map<DalOperationType, HttpMethod> HTTP_METHODS = new EnumMap<>(Map.of(
        DalOperationType.CREATE, HttpMethod.POST,
        DalOperationType.READ, HttpMethod.GET,
        DalOperationType.READ_ONE, HttpMethod.GET,
        DalOperationType.UPDATE, HttpMethod.PATCH,
        DalOperationType.DELETE, HttpMethod.DELETE
    ));

    private DalRestOperationMapping() {
    }

    /**
     * Returns the absolute collection path of a DAL, or its template when given {@link #COLLECTION_PATH}.
     *
     * @param dalName the name of the DAL, or a path template
     * @return the absolute path
     */
    public static String collectionPath(String dalName) {
        return DalApiV1.BASE_PATH + "/" + dalName;
    }

    /**
     * Returns the absolute item path template of a DAL, or the fully templated form when given
     * {@link #COLLECTION_PATH}.
     *
     * @param dalName the name of the DAL, or a path template
     * @return the absolute path template
     */
    public static String itemPath(String dalName) {
        return collectionPath(dalName) + "/{" + DalApiV1.PATH_VARIABLE_ID + "}";
    }

    /**
     * Returns the HTTP method serving an operation.
     *
     * @param operation the operation
     * @return its HTTP method
     */
    public static HttpMethod httpMethod(DalOperationType operation) {
        return Objects.requireNonNull(HTTP_METHODS.get(operation));
    }

    /**
     * Returns the operations sharing the URI of an operation, that operation included.
     *
     * @param operation the operation
     * @return the operations served by the same URI
     */
    public static Set<DalOperationType> uriGroup(DalOperationType operation) {
        return COLLECTION_OPERATIONS.contains(operation) ? COLLECTION_OPERATIONS : ITEM_OPERATIONS;
    }

    /**
     * Returns the HTTP methods the URI of an attempted operation still serves, given the operations a DAL
     * exposes: the {@code Allow} header of a {@code 405} response. Empty when the URI serves nothing.
     *
     * @param exposed   the operations the DAL exposes on REST
     * @param attempted the attempted operation, not exposed
     * @return the allowed methods, in operation order, without duplicates
     */
    public static Set<HttpMethod> allowedMethods(Set<DalOperationType> exposed, DalOperationType attempted) {
        Set<HttpMethod> allowed = new LinkedHashSet<>();
        for (DalOperationType sibling : uriGroup(attempted)) {
            if (exposed.contains(sibling)) {
                allowed.add(httpMethod(sibling));
            }
        }
        return allowed;
    }
}
