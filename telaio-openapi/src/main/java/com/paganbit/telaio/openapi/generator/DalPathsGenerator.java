package com.paganbit.telaio.openapi.generator;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.paganbit.telaio.core.adapter.DalOperationType;
import com.paganbit.telaio.openapi.introspection.DalEntitySchemaResolver;
import com.paganbit.telaio.web.DalRestApiV1;
import com.paganbit.telaio.web.DalRestOperationMapping;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.media.*;
import io.swagger.v3.oas.models.parameters.Parameter;
import io.swagger.v3.oas.models.parameters.RequestBody;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import org.springdoc.core.utils.Constants;
import org.springframework.http.HttpStatus;
import tools.jackson.databind.ObjectMapper;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.Predicate;

/**
 * Builds the OpenAPI operations of one DAL, typed to its entity and id, on a collection path and an item
 * path.
 *
 * <p>Each exposed operation lands on the path and the HTTP method of {@link DalRestOperationMapping}. A
 * path left without operations is not added. The operations are tagged with the capitalized DAL name, or
 * with {@code DAL} when tagging per DAL is off.</p>
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
public class DalPathsGenerator {

    private final DalEntitySchemaResolver schemaResolver;
    private final FilterParameterDescriber filterDescriber;
    private final ObjectMapper objectMapper;
    private final Predicate<Class<?>> simpleTypePredicate;
    private final boolean tagPerDal;

    private static final String DEFAULT_TAG = "DAL";
    private static final String ACCESS_DENIED_MESSAGE = "Access denied";
    private static final String CONCURRENT_MODIFICATION_MESSAGE =
        "Concurrent modification of a versioned entity: re-read and retry";
    private static final String DAL_SERVICE_OR_ENTITY_NOT_FOUND_MESSAGE = "DAL service or entity not found";
    private static final String MALFORMED_READ_REQUEST_MESSAGE = "Malformed or inapplicable filter or sort";
    private static final String MALFORMED_ID_MESSAGE = "Malformed resource identifier";
    private static final String UNEXPECTED_ERROR_MESSAGE = "Unexpected error";

    /**
     * Creates the generator.
     *
     * @param schemaResolver      the resolver of the entity schemas
     * @param filterDescriber     the describer of the {@code q} parameter
     * @param objectMapper        the mapper rendering the example of a composite id
     * @param simpleTypePredicate the predicate telling which identifier types travel as their string form
     * @param tagPerDal           whether the operations are tagged with the DAL name
     */
    public DalPathsGenerator(
        DalEntitySchemaResolver schemaResolver,
        FilterParameterDescriber filterDescriber,
        ObjectMapper objectMapper,
        Predicate<Class<?>> simpleTypePredicate,
        boolean tagPerDal
    ) {
        this.schemaResolver = schemaResolver;
        this.filterDescriber = filterDescriber;
        this.objectMapper = objectMapper;
        this.simpleTypePredicate = simpleTypePredicate;
        this.tagPerDal = tagPerDal;
    }

    /**
     * Adds the paths of a DAL to a document, with its exposed operations only.
     *
     * @param openApi           the document, with its paths and components initialized
     * @param dalName           the name of the DAL
     * @param entityClass       the entity type of the DAL
     * @param idClass           the id type of the DAL
     * @param problemDetailRef  the {@code $ref} schema of the {@code ProblemDetail} error body
     * @param exposedOperations the operations the DAL exposes on the REST channel
     */
    @SuppressWarnings("squid:S1075")
    public void generate(
        OpenAPI openApi,
        String dalName,
        Class<?> entityClass,
        Class<?> idClass,
        Schema<?> problemDetailRef,
        Set<DalOperationType> exposedOperations
    ) {
        Schema<?> entityRef = schemaResolver.resolveAndRegister(entityClass, openApi);
        String tag = tagPerDal ? capitalize(dalName) : DEFAULT_TAG;

        PathItem collection = new PathItem();
        PathItem item = new PathItem();
        for (DalOperationType operation : exposedOperations) {
            boolean onCollection =
                DalRestOperationMapping.uriGroup(operation) == DalRestOperationMapping.COLLECTION_OPERATIONS;
            PathItem target = onCollection ? collection : item;
            PathItem.HttpMethod method =
                PathItem.HttpMethod.valueOf(DalRestOperationMapping.httpMethod(operation).name());
            target.operation(method,
                describe(operation, dalName, tag, entityClass, entityRef, idClass, problemDetailRef));
        }

        if (!collection.readOperations().isEmpty()) {
            openApi.getPaths().addPathItem(DalRestOperationMapping.collectionPath(dalName), collection);
        }
        if (!item.readOperations().isEmpty()) {
            openApi.getPaths().addPathItem(DalRestOperationMapping.itemPath(dalName), item);
        }
    }

    private Operation describe(
        DalOperationType operation,
        String dalName,
        String tag,
        Class<?> entityClass,
        Schema<?> entityRef,
        Class<?> idClass,
        Schema<?> problemDetailRef
    ) {
        return switch (operation) {
            case CREATE -> createOperation(dalName, tag, entityRef, problemDetailRef);
            case READ -> readOperation(dalName, tag, entityClass, entityRef, problemDetailRef);
            case READ_ONE -> readOneOperation(dalName, tag, entityRef, idClass, problemDetailRef);
            case UPDATE -> updateOperation(dalName, tag, entityRef, idClass, problemDetailRef);
            case DELETE -> deleteOperation(dalName, tag, idClass, problemDetailRef);
        };
    }

    private Operation createOperation(
        String dalName, String tag, Schema<?> entityRef, Schema<?> problemDetailRef
    ) {
        return baseOperation(tag, "create_" + dalName, "Create a new " + dalName + " entity")
            .requestBody(jsonRequestBody(entityRef))
            .responses(new ApiResponses()
                .addApiResponse(code(HttpStatus.CREATED), jsonResponse("Entity created", entityRef))
                .addApiResponse(code(HttpStatus.BAD_REQUEST), problemResponse("Validation failed", problemDetailRef))
                .addApiResponse(code(HttpStatus.FORBIDDEN), problemResponse(ACCESS_DENIED_MESSAGE, problemDetailRef))
                .addApiResponse(code(HttpStatus.NOT_FOUND), problemResponse("DAL service not found", problemDetailRef))
                .addApiResponse(code(HttpStatus.INTERNAL_SERVER_ERROR),
                    problemResponse(UNEXPECTED_ERROR_MESSAGE, problemDetailRef)));
    }

    private Operation readOperation(
        String dalName, String tag, Class<?> entityClass, Schema<?> entityRef, Schema<?> problemDetailRef
    ) {
        Operation operation =
            baseOperation(tag, "read_" + dalName, "Read a page of " + dalName + " entities");
        operation.addParametersItem(filterDescriber.describe(entityClass));
        pageableParameters().forEach(operation::addParametersItem);
        return operation.responses(new ApiResponses()
            .addApiResponse(code(HttpStatus.OK), jsonResponse("Page of entities", pageSchema(entityRef)))
            .addApiResponse(code(HttpStatus.BAD_REQUEST),
                problemResponse(MALFORMED_READ_REQUEST_MESSAGE, problemDetailRef))
            .addApiResponse(code(HttpStatus.FORBIDDEN), problemResponse(ACCESS_DENIED_MESSAGE, problemDetailRef))
            .addApiResponse(code(HttpStatus.NOT_FOUND), problemResponse("DAL service not found", problemDetailRef))
            .addApiResponse(code(HttpStatus.INTERNAL_SERVER_ERROR),
                problemResponse(UNEXPECTED_ERROR_MESSAGE, problemDetailRef)));
    }

    private Operation readOneOperation(
        String dalName, String tag, Schema<?> entityRef, Class<?> idClass, Schema<?> problemDetailRef
    ) {
        return baseOperation(tag, "readOne_" + dalName, "Read a single " + dalName + " entity by id")
            .addParametersItem(idParameter(idClass))
            .responses(new ApiResponses()
                .addApiResponse(code(HttpStatus.OK), jsonResponse("Entity found", entityRef))
                .addApiResponse(code(HttpStatus.BAD_REQUEST), problemResponse(MALFORMED_ID_MESSAGE, problemDetailRef))
                .addApiResponse(code(HttpStatus.FORBIDDEN), problemResponse(ACCESS_DENIED_MESSAGE, problemDetailRef))
                .addApiResponse(code(HttpStatus.NOT_FOUND),
                    problemResponse(DAL_SERVICE_OR_ENTITY_NOT_FOUND_MESSAGE, problemDetailRef))
                .addApiResponse(code(HttpStatus.INTERNAL_SERVER_ERROR),
                    problemResponse(UNEXPECTED_ERROR_MESSAGE, problemDetailRef)));
    }

    private Operation updateOperation(
        String dalName, String tag, Schema<?> entityRef, Class<?> idClass, Schema<?> problemDetailRef
    ) {
        return baseOperation(tag, "update_" + dalName,
            "Update a " + dalName + " entity by id (RFC 7396 JSON merge patch)")
            .addParametersItem(idParameter(idClass))
            .requestBody(jsonRequestBody(entityRef))
            .responses(new ApiResponses()
                .addApiResponse(code(HttpStatus.OK), jsonResponse("Entity updated", entityRef))
                .addApiResponse(code(HttpStatus.NO_CONTENT), emptyResponse("Update applied, no content returned"))
                .addApiResponse(code(HttpStatus.BAD_REQUEST),
                    problemResponse("Validation failed or malformed resource identifier", problemDetailRef))
                .addApiResponse(code(HttpStatus.FORBIDDEN), problemResponse(ACCESS_DENIED_MESSAGE, problemDetailRef))
                .addApiResponse(code(HttpStatus.NOT_FOUND),
                    problemResponse(DAL_SERVICE_OR_ENTITY_NOT_FOUND_MESSAGE, problemDetailRef))
                .addApiResponse(code(HttpStatus.CONFLICT),
                    problemResponse(CONCURRENT_MODIFICATION_MESSAGE, problemDetailRef))
                .addApiResponse(code(HttpStatus.INTERNAL_SERVER_ERROR),
                    problemResponse(UNEXPECTED_ERROR_MESSAGE, problemDetailRef)));
    }

    private Operation deleteOperation(String dalName, String tag, Class<?> idClass, Schema<?> problemDetailRef) {
        return baseOperation(tag, "delete_" + dalName, "Delete a " + dalName + " entity by id")
            .addParametersItem(idParameter(idClass))
            .responses(new ApiResponses()
                .addApiResponse(code(HttpStatus.NO_CONTENT), emptyResponse("Entity deleted"))
                .addApiResponse(code(HttpStatus.BAD_REQUEST), problemResponse(MALFORMED_ID_MESSAGE, problemDetailRef))
                .addApiResponse(code(HttpStatus.FORBIDDEN), problemResponse(ACCESS_DENIED_MESSAGE, problemDetailRef))
                .addApiResponse(code(HttpStatus.NOT_FOUND),
                    problemResponse(DAL_SERVICE_OR_ENTITY_NOT_FOUND_MESSAGE, problemDetailRef))
                .addApiResponse(code(HttpStatus.CONFLICT),
                    problemResponse(CONCURRENT_MODIFICATION_MESSAGE, problemDetailRef))
                .addApiResponse(code(HttpStatus.INTERNAL_SERVER_ERROR),
                    problemResponse(UNEXPECTED_ERROR_MESSAGE, problemDetailRef)));
    }

    /**
     * The key of an {@link ApiResponses} entry: the status code.
     */
    private static String code(HttpStatus status) {
        return String.valueOf(status.value());
    }

    private Operation baseOperation(String tag, String operationId, String summary) {
        return new Operation().addTagsItem(tag).operationId(operationId).summary(summary);
    }

    /**
     * Capitalizes the first character of the DAL name, for the tag.
     */
    private static String capitalize(String value) {
        if (value.isEmpty()) {
            return value;
        }
        return Character.toUpperCase(value.charAt(0)) + value.substring(1);
    }

    private Parameter idParameter(Class<?> idClass) {
        StringSchema schema = new StringSchema();
        String description = "Identifier of the entity.";
        if (!simpleTypePredicate.test(idClass)) {
            String idJson = objectMapper.writeValueAsString(idSkeleton(idClass));
            description += " Composite identifier: a Base64 URL-safe encoded JSON representation of the id"
                + " object, e.g. the encoding of " + idJson + ".";
            schema.example(base64Url(idJson));
        }
        return new Parameter()
            .name(DalRestApiV1.PATH_VARIABLE_ID)
            .in("path")
            .required(true)
            .description(description)
            .schema(schema);
    }

    /**
     * Builds the placeholder JSON of a composite id, keyed by JSON name.
     */
    private Map<String, Object> idSkeleton(Class<?> idClass) {
        Map<String, Object> skeleton = new LinkedHashMap<>();
        for (Field field : declaredFields(idClass)) {
            skeleton.put(jsonName(field), placeholder(field.getType()));
        }
        return skeleton;
    }

    private static String jsonName(Field field) {
        JsonProperty annotation = field.getAnnotation(JsonProperty.class);
        return annotation != null && !annotation.value().isEmpty() ? annotation.value() : field.getName();
    }

    private static Object placeholder(Class<?> type) {
        if (type == boolean.class || type == Boolean.class) {
            return false;
        }
        if (Number.class.isAssignableFrom(boxed(type))) {
            return 0;
        }
        return "string";
    }

    private static Set<Field> declaredFields(Class<?> type) {
        Set<Field> fields = new LinkedHashSet<>();
        for (Class<?> current = type; current != null && current != Object.class;
             current = current.getSuperclass()) {
            for (Field field : current.getDeclaredFields()) {
                if (!Modifier.isStatic(field.getModifiers()) && !field.isSynthetic()) {
                    fields.add(field);
                }
            }
        }
        return fields;
    }

    private static Class<?> boxed(Class<?> type) {
        if (type == int.class) return Integer.class;
        if (type == long.class) return Long.class;
        if (type == double.class) return Double.class;
        if (type == float.class) return Float.class;
        if (type == short.class) return Short.class;
        if (type == byte.class) return Byte.class;
        return type;
    }

    private static String base64Url(String value) {
        return Base64.getUrlEncoder().withoutPadding()
            .encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }

    private List<Parameter> pageableParameters() {
        IntegerSchema pageNumberSchema = new IntegerSchema();
        pageNumberSchema.setMinimum(BigDecimal.ZERO);
        pageNumberSchema.setDefault(0);
        Parameter page = new Parameter().name("page").in(Constants.QUERY_PARAM).required(false)
            .description("Zero-based page index (0..N).")
            .schema(pageNumberSchema);

        IntegerSchema pageSizeSchema = new IntegerSchema();
        pageSizeSchema.setMinimum(BigDecimal.ONE);
        pageSizeSchema.setDefault(20);
        Parameter size = new Parameter().name("size").in(Constants.QUERY_PARAM).required(false)
            .description("The size of the page to be returned.")
            .schema(pageSizeSchema);

        Parameter sort = new Parameter().name("sort").in(Constants.QUERY_PARAM).required(false)
            .description("Sorting criteria in the format: property,(asc|desc). "
                + "Properties use the JSON field names of the entity, as in responses. "
                + "Repeat for multiple fields.")
            .schema(new ArraySchema().items(new StringSchema()));
        return List.of(page, size, sort);
    }

    /**
     * The shape of the read response: a {@code content} array and a {@code page} metadata object.
     */
    private Schema<?> pageSchema(Schema<?> entityRef) {
        ObjectSchema pageMetadata = new ObjectSchema();
        String int64 = "int64";
        pageMetadata.addProperty("size", new IntegerSchema().format(int64));
        pageMetadata.addProperty("number", new IntegerSchema().format(int64));
        pageMetadata.addProperty("totalElements", new IntegerSchema().format(int64));
        pageMetadata.addProperty("totalPages", new IntegerSchema().format(int64));

        ObjectSchema pageSchema = new ObjectSchema();
        pageSchema.addProperty("content", new ArraySchema().items(entityRef));
        pageSchema.addProperty("page", pageMetadata);
        return pageSchema;
    }

    private RequestBody jsonRequestBody(Schema<?> schema) {
        return new RequestBody().required(true).content(jsonContent(schema));
    }

    private ApiResponse jsonResponse(String description, Schema<?> schema) {
        return new ApiResponse().description(description).content(jsonContent(schema));
    }

    /**
     * An error response: the {@code ProblemDetail} schema as {@code application/problem+json}.
     */
    private ApiResponse problemResponse(String description, Schema<?> problemDetailRef) {
        Content content = new Content().addMediaType(
            org.springframework.http.MediaType.APPLICATION_PROBLEM_JSON_VALUE,
            new MediaType().schema(problemDetailRef)
        );
        return new ApiResponse().description(description).content(content);
    }

    private ApiResponse emptyResponse(String description) {
        return new ApiResponse().description(description);
    }

    private Content jsonContent(Schema<?> schema) {
        return new Content().addMediaType(
            org.springframework.http.MediaType.APPLICATION_JSON_VALUE,
            new MediaType().schema(schema)
        );
    }
}
