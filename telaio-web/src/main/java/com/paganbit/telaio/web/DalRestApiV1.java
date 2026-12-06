package com.paganbit.telaio.web;

import com.paganbit.telaio.web.annotation.DalId;
import com.paganbit.telaio.web.annotation.DalPayload;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.parameters.RequestBody;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PagedModel;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * The REST contract of the DAL services, version 1.
 *
 * <p>The path constants alias {@link com.paganbit.telaio.rest.contract.v1.DalApiV1}. The URI templates and
 * the HTTP method of each operation come from {@link DalRestOperationMapping}.</p>
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
@RequestMapping(DalRestApiV1.BASE_PATH)
@Tag(name = "DAL API v1", description = "RESTful endpoints for DAL services")
public interface DalRestApiV1 {

    /**
     * The base path of the API.
     */
    String BASE_PATH = com.paganbit.telaio.rest.contract.v1.DalApiV1.BASE_PATH;

    /**
     * The path variable naming the DAL.
     */
    String PATH_VARIABLE_DAL_NAME = com.paganbit.telaio.rest.contract.v1.DalApiV1.PATH_VARIABLE_DAL_NAME;

    /**
     * The path variable holding the entity identifier.
     */
    String PATH_VARIABLE_ID = com.paganbit.telaio.rest.contract.v1.DalApiV1.PATH_VARIABLE_ID;

    /**
     * The request parameter holding the filter expression.
     */
    String REQUEST_PARAM_FILTER = com.paganbit.telaio.rest.contract.v1.DalApiV1.REQUEST_PARAM_FILTER;

    /**
     * Creates an entity in a DAL.
     *
     * @param dalName the name of the DAL
     * @param input   the JSON object of the body, with its decimal numbers as {@link java.math.BigDecimal}
     * @return the created entity
     */
    @PostMapping(
        value = DalRestOperationMapping.COLLECTION_PATH,
        consumes = MediaType.APPLICATION_JSON_VALUE,
        produces = MediaType.APPLICATION_JSON_VALUE
    )
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(
        summary = "Create a new object in the specified DAL",
        requestBody = @RequestBody(
            required = true,
            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE, schema = @Schema(type = "object"))))
    @ApiResponse(responseCode = "201", description = "Entity created")
    @ApiResponse(
        responseCode = "400",
        description = "Validation failed",
        content = @Content(
            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
            schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(
        responseCode = "403",
        description = "Access denied",
        content = @Content(
            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
            schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(
        responseCode = "404",
        description = "DAL service not found",
        content = @Content(
            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
            schema = @Schema(implementation = ProblemDetail.class)))
    Object create(
        @PathVariable String dalName,
        @DalPayload Map<String, Object> input
    );

    /**
     * Reads a page of the entities of a DAL.
     *
     * @param dalName  the name of the DAL
     * @param filter   the filter expression, or {@code null} for none
     * @param pageable the page request
     * @return the page
     */
    @GetMapping(
        value = DalRestOperationMapping.COLLECTION_PATH,
        produces = MediaType.APPLICATION_JSON_VALUE
    )
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "Read a page of objects from the specified DAL")
    @ApiResponse(responseCode = "200", description = "Page of entities")
    @ApiResponse(
        responseCode = "400",
        description = "Malformed or inapplicable filter or sort",
        content = @Content(
            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
            schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(
        responseCode = "403",
        description = "Access denied",
        content = @Content(
            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
            schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(
        responseCode = "404",
        description = "DAL service not found",
        content = @Content(
            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
            schema = @Schema(implementation = ProblemDetail.class)))
    PagedModel<Object> read(
        @PathVariable String dalName,
        @RequestParam(value = REQUEST_PARAM_FILTER, required = false) String filter,
        @ParameterObject Pageable pageable
    );

    /**
     * Reads one entity of a DAL by id.
     *
     * @param dalName the name of the DAL
     * @param id      the entity identifier, decoded to the identifier type of the DAL
     * @return the entity
     */
    @GetMapping(
        value = DalRestOperationMapping.ITEM_PATH,
        produces = MediaType.APPLICATION_JSON_VALUE
    )
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "Read a single object from the specified DAL by ID")
    @ApiResponse(responseCode = "200", description = "Entity found")
    @ApiResponse(
        responseCode = "400",
        description = "Malformed resource identifier",
        content = @Content(
            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
            schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(
        responseCode = "403",
        description = "Access denied",
        content = @Content(
            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
            schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(
        responseCode = "404",
        description = "DAL service or entity not found",
        content = @Content(
            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
            schema = @Schema(implementation = ProblemDetail.class)))
    Object readOne(
        @PathVariable String dalName,
        @Parameter(name = PATH_VARIABLE_ID, schema = @Schema(type = "string"), in = ParameterIn.PATH)
        @DalId Object id
    );

    /**
     * Updates an entity of a DAL by id.
     *
     * @param dalName the name of the DAL
     * @param id      the entity identifier, decoded to the identifier type of the DAL
     * @param patch   the JSON object of the body, with its decimal numbers as {@link java.math.BigDecimal}
     * @return {@code 200} with the updated entity, or {@code 204} when it cannot be read back
     */
    @PatchMapping(
        value = DalRestOperationMapping.ITEM_PATH,
        consumes = MediaType.APPLICATION_JSON_VALUE,
        produces = MediaType.APPLICATION_JSON_VALUE
    )
    @Operation(
        summary = "Update an object in the specified DAL by ID",
        requestBody = @RequestBody(
            required = true,
            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE, schema = @Schema(type = "object"))))
    @ApiResponse(responseCode = "200", description = "Entity updated")
    @ApiResponse(responseCode = "204", description = "Update applied, no content returned", content = @Content)
    @ApiResponse(
        responseCode = "400",
        description = "Validation failed or malformed resource identifier",
        content = @Content(
            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
            schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(
        responseCode = "403",
        description = "Access denied",
        content = @Content(
            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
            schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(
        responseCode = "404",
        description = "DAL service or entity not found",
        content = @Content(
            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
            schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(
        responseCode = "409",
        description = "Concurrent modification of a versioned entity: re-read and retry",
        content = @Content(
            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
            schema = @Schema(implementation = ProblemDetail.class)))
    ResponseEntity<Object> update(
        @PathVariable String dalName,
        @Parameter(name = PATH_VARIABLE_ID, schema = @Schema(type = "string"), in = ParameterIn.PATH)
        @DalId Object id,
        @DalPayload Map<String, Object> patch
    );

    /**
     * Deletes an entity of a DAL by id.
     *
     * @param dalName the name of the DAL
     * @param id      the entity identifier, decoded to the identifier type of the DAL
     */
    @DeleteMapping(value = DalRestOperationMapping.ITEM_PATH)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete an object in the specified DAL by ID")
    @ApiResponse(responseCode = "204", description = "Entity deleted")
    @ApiResponse(
        responseCode = "400",
        description = "Malformed resource identifier",
        content = @Content(
            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
            schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(
        responseCode = "403",
        description = "Access denied",
        content = @Content(
            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
            schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(
        responseCode = "404",
        description = "DAL service or entity not found",
        content = @Content(
            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
            schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(
        responseCode = "409",
        description = "Concurrent modification of a versioned entity: re-read and retry",
        content = @Content(
            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
            schema = @Schema(implementation = ProblemDetail.class)))
    void delete(
        @PathVariable String dalName,
        @Parameter(name = PATH_VARIABLE_ID, schema = @Schema(type = "string"), in = ParameterIn.PATH)
        @DalId Object id
    );
}
