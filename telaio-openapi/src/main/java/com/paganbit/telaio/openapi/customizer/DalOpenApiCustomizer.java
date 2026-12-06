package com.paganbit.telaio.openapi.customizer;

import com.paganbit.telaio.core.Dal;
import com.paganbit.telaio.core.adapter.DalOperationType;
import com.paganbit.telaio.core.registry.DalCatalog;
import com.paganbit.telaio.core.registry.DalDefinitionEntry;
import com.paganbit.telaio.openapi.generator.DalPathsGenerator;
import com.paganbit.telaio.openapi.introspection.DalEntitySchemaResolver;
import com.paganbit.telaio.web.DalRestApiV1;
import com.paganbit.telaio.web.DalRestOperationMapping;
import com.paganbit.telaio.web.TelaioOpenApiGroupCustomizer;
import com.paganbit.telaio.web.channel.DalRestChannelDefinition;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.Paths;
import io.swagger.v3.oas.models.media.Schema;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ProblemDetail;

import java.util.HashSet;
import java.util.Set;

/**
 * {@link TelaioOpenApiGroupCustomizer} that replaces the templated operations of {@link DalRestApiV1} with
 * the operations of each DAL on the REST channel.
 *
 * <p>Internal DALs and DALs exposing nothing on REST are not documented. A DAL whose generation fails is
 * skipped and logged. The tags no operation references are removed.</p>
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
public class DalOpenApiCustomizer implements TelaioOpenApiGroupCustomizer {

    private static final Logger log = LoggerFactory.getLogger(DalOpenApiCustomizer.class);

    private final DalCatalog catalog;
    private final DalRestChannelDefinition restChannel;
    private final DalPathsGenerator pathsGenerator;
    private final DalEntitySchemaResolver schemaResolver;

    /**
     * Creates the customizer.
     *
     * @param catalog        the catalog of the DALs
     * @param restChannel    the definition of the REST channel
     * @param pathsGenerator the generator of the paths of each DAL
     * @param schemaResolver the resolver of the entity and error schemas
     */
    public DalOpenApiCustomizer(
        DalCatalog catalog,
        DalRestChannelDefinition restChannel,
        DalPathsGenerator pathsGenerator,
        DalEntitySchemaResolver schemaResolver
    ) {
        this.catalog = catalog;
        this.restChannel = restChannel;
        this.pathsGenerator = pathsGenerator;
        this.schemaResolver = schemaResolver;
    }

    @Override
    public void customise(OpenAPI openApi) {
        if (openApi.getPaths() == null) {
            openApi.setPaths(new Paths());
        }
        schemaResolver.ensureComponents(openApi);
        removeGenericTemplatedPaths(openApi);

        // The RFC 9457 error-body schema is registered once and referenced by every error response
        Schema<?> problemDetailRef = schemaResolver.resolveAndRegister(ProblemDetail.class, openApi);

        for (DalDefinitionEntry entry : catalog.getAllDefinitions()) {
            documentDal(openApi, entry, problemDetailRef);
        }

        pruneUnusedTags(openApi);
    }

    /**
     * Adds the operations of one DAL, unless it is internal or exposes nothing on REST.
     */
    private void documentDal(OpenAPI openApi, DalDefinitionEntry entry, Schema<?> problemDetailRef) {
        if (entry.internal()) {
            log.debug("DAL '{}' is internal: not documented in OpenAPI", entry.name());
            return;
        }
        Set<DalOperationType> exposed = restChannel.exposedOperations(entry.dalClass());
        if (exposed.isEmpty()) {
            log.debug("DAL '{}' exposes no operation on REST: not documented in OpenAPI", entry.name());
            return;
        }
        try {
            Dal<?, ?> dal = catalog.getServiceByName(entry.name());
            pathsGenerator.generate(openApi, entry.name(), dal.getEntityClass(), dal.getIdClass(),
                problemDetailRef, exposed);
        } catch (RuntimeException ex) {
            // One failing DAL must not break the documentation of the others
            log.warn("Skipping OpenAPI generation for DAL '{}': {}", entry.name(), ex.getMessage());
        }
    }

    /**
     * Removes the templated collection and item paths of the controller.
     */
    private void removeGenericTemplatedPaths(OpenAPI openApi) {
        openApi.getPaths().remove(DalRestOperationMapping.collectionPath(DalRestOperationMapping.COLLECTION_PATH));
        openApi.getPaths().remove(DalRestOperationMapping.itemPath(DalRestOperationMapping.COLLECTION_PATH));
    }

    /**
     * Removes the tags no operation references, the tag of the controller among them.
     */
    private void pruneUnusedTags(OpenAPI openApi) {
        if (openApi.getTags() == null || openApi.getTags().isEmpty()) {
            return;
        }
        Set<String> usedTags = new HashSet<>();
        for (PathItem pathItem : openApi.getPaths().values()) {
            for (Operation operation : pathItem.readOperations()) {
                if (operation.getTags() != null) {
                    usedTags.addAll(operation.getTags());
                }
            }
        }
        openApi.getTags().removeIf(tag -> !usedTags.contains(tag.getName()));
        if (openApi.getTags().isEmpty()) {
            openApi.setTags(null);
        }
    }
}
