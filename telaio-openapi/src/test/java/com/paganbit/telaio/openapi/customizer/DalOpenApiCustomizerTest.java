package com.paganbit.telaio.openapi.customizer;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.paganbit.telaio.core.Dal;
import com.paganbit.telaio.core.adapter.DalOperationType;
import com.paganbit.telaio.core.json.JsonPropertyPathResolver;
import com.paganbit.telaio.core.registry.DalDefinitionEntry;
import com.paganbit.telaio.core.registry.DalManager;
import com.paganbit.telaio.introspection.DefaultSimpleTypePredicate;
import com.paganbit.telaio.openapi.generator.DalPathsGenerator;
import com.paganbit.telaio.openapi.generator.FilterParameterDescriber;
import com.paganbit.telaio.openapi.introspection.DalEntitySchemaResolver;
import com.paganbit.telaio.web.annotation.DalWeb;
import com.paganbit.telaio.web.channel.DalRestChannelDefinition;
import com.turkraft.springfilter.parser.node.FilterNode;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.Paths;
import io.swagger.v3.oas.models.parameters.Parameter;
import io.swagger.v3.oas.models.tags.Tag;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

/**
 * Unit tests for {@link DalOpenApiCustomizer}: the DALs documented, the templated paths removed, and the
 * tags pruned.
 */
class DalOpenApiCustomizerTest {

    private static final String GENERIC_COLLECTION = "/dal/v1/{dalName}";
    private static final String GENERIC_ITEM = "/dal/v1/{dalName}/{id}";

    private final ObjectMapper objectMapper = JsonMapper.builder().build();

    private DalOpenApiCustomizer customizer(DalManager dalManager) {
        final var schemaResolver = new DalEntitySchemaResolver();
        final var jsonPathResolver = new JsonPropertyPathResolver(objectMapper);
        final var simpleTypePredicate = new DefaultSimpleTypePredicate();
        final var describer = new FilterParameterDescriber(jsonPathResolver, simpleTypePredicate, true);
        final var generator = new DalPathsGenerator(schemaResolver, describer, objectMapper, simpleTypePredicate, true);
        return new DalOpenApiCustomizer(dalManager, new DalRestChannelDefinition(), generator, schemaResolver);
    }

    @Test
    void customise_addsThePathsOfEachDal_andRemovesTheTemplatedOnes() {
        DalManager dalManager = mock(DalManager.class);
        when(dalManager.getAllDefinitions())
            .thenReturn(List.of(new DalDefinitionEntry("products", TestProductDal.class)));
        doReturn(new TestProductDal()).when(dalManager).getServiceByName("products");

        OpenAPI openApi = new OpenAPI().paths(new Paths());
        openApi.getPaths().addPathItem(GENERIC_COLLECTION, new PathItem().post(new Operation()));
        openApi.getPaths().addPathItem(GENERIC_ITEM, new PathItem().get(new Operation()));

        customizer(dalManager).customise(openApi);

        // Generic templated operations are gone, concrete per-DAL ones are present.
        assertThat(openApi.getPaths()).doesNotContainKeys(GENERIC_COLLECTION, GENERIC_ITEM);
        assertThat(openApi.getPaths()).containsKeys("/dal/v1/products", "/dal/v1/products/{id}");

        PathItem collection = openApi.getPaths().get("/dal/v1/products");
        assertThat(collection.getPost()).isNotNull();
        assertThat(collection.getGet()).isNotNull();
        assertThat(collection.getGet().getParameters())
            .extracting(Parameter::getName)
            .contains("q", "page", "size", "sort");

        PathItem item = openApi.getPaths().get("/dal/v1/products/{id}");
        assertThat(item.getGet()).isNotNull();
        assertThat(item.getPatch()).isNotNull();
        assertThat(item.getDelete()).isNotNull();
        assertThat(item.getGet().getParameters()).extracting(Parameter::getName).contains("id");

        // Operations are tagged per DAL, with a capitalized display title.
        assertThat(collection.getPost().getTags()).contains("Products");

        // Entity and the shared ProblemDetail error-body schema are registered (Jackson @JsonProperty honored).
        assertThat(openApi.getComponents().getSchemas().keySet())
            .anyMatch(name -> name.contains("Product"));
        assertThat(openApi.getComponents().getSchemas().keySet())
            .anyMatch(name -> name.contains("ProblemDetail"));
    }

    @Test
    void customise_doesNotDocumentAnInternalDal() {
        DalManager dalManager = mock(DalManager.class);
        when(dalManager.getAllDefinitions())
            .thenReturn(List.of(new DalDefinitionEntry("products", TestProductDal.class, true)));

        OpenAPI openApi = new OpenAPI().paths(new Paths());
        openApi.getPaths().addPathItem(GENERIC_COLLECTION, new PathItem().post(new Operation()));
        openApi.getPaths().addPathItem(GENERIC_ITEM, new PathItem().get(new Operation()));

        customizer(dalManager).customise(openApi);

        // Generic templated paths are still removed, but no concrete per-DAL paths are synthesized.
        assertThat(openApi.getPaths()).doesNotContainKeys(GENERIC_COLLECTION, GENERIC_ITEM);
        assertThat(openApi.getPaths()).doesNotContainKeys("/dal/v1/products", "/dal/v1/products/{id}");
        assertThat(openApi.getPaths()).isEmpty();
        // The DAL is never resolved, since it is skipped before service lookup.
        verify(dalManager, never()).getServiceByName("products");
    }

    @Test
    void customise_documentsTheExposedOperationsOnly() {
        DalManager dalManager = mock(DalManager.class);
        when(dalManager.getAllDefinitions())
            .thenReturn(List.of(new DalDefinitionEntry("products", AppendOnlyProductDal.class)));
        doReturn(new AppendOnlyProductDal()).when(dalManager).getServiceByName("products");

        OpenAPI openApi = new OpenAPI().paths(new Paths());
        openApi.getPaths().addPathItem(GENERIC_COLLECTION, new PathItem().post(new Operation()));
        openApi.getPaths().addPathItem(GENERIC_ITEM, new PathItem().get(new Operation()));

        customizer(dalManager).customise(openApi);

        // Only the collection path is synthesized; the item path (read-one/update/delete) is absent.
        assertThat(openApi.getPaths()).containsKey("/dal/v1/products");
        assertThat(openApi.getPaths()).doesNotContainKey("/dal/v1/products/{id}");

        PathItem collection = openApi.getPaths().get("/dal/v1/products");
        assertThat(collection.getPost()).isNotNull();
        assertThat(collection.getGet()).isNotNull();
    }

    @Test
    void customise_doesNotDocumentADalHiddenFromRest() {
        DalManager dalManager = mock(DalManager.class);
        when(dalManager.getAllDefinitions())
            .thenReturn(List.of(new DalDefinitionEntry("products", HiddenProductDal.class)));

        OpenAPI openApi = new OpenAPI().paths(new Paths());
        openApi.getPaths().addPathItem(GENERIC_COLLECTION, new PathItem().post(new Operation()));

        customizer(dalManager).customise(openApi);

        // @DalWeb(operations = {}) means "not on REST": no path, and the DAL is never even resolved.
        assertThat(openApi.getPaths()).isEmpty();
        verify(dalManager, never()).getServiceByName("products");
    }

    @Test
    void customise_withEmptyCatalog_addsNothing() {
        DalManager dalManager = mock(DalManager.class);
        when(dalManager.getAllDefinitions()).thenReturn(List.of());

        OpenAPI openApi = new OpenAPI().paths(new Paths());
        openApi.getPaths().addPathItem(GENERIC_COLLECTION, new PathItem().post(new Operation()));

        customizer(dalManager).customise(openApi);

        assertThat(openApi.getPaths()).doesNotContainKey(GENERIC_COLLECTION);
        assertThat(openApi.getPaths()).isEmpty();
    }

    @Test
    void customise_withoutPaths_createsThem() {
        DalManager dalManager = mock(DalManager.class);
        when(dalManager.getAllDefinitions())
            .thenReturn(List.of(new DalDefinitionEntry("products", TestProductDal.class)));
        doReturn(new TestProductDal()).when(dalManager).getServiceByName("products");

        // A document without a Paths container: the customizer must create one.
        OpenAPI openApi = new OpenAPI();

        customizer(dalManager).customise(openApi);

        assertThat(openApi.getPaths()).isNotNull();
        assertThat(openApi.getPaths()).containsKey("/dal/v1/products");
    }

    @Test
    void customise_skipsAFailingDalAndDocumentsTheOthers() {
        DalManager dalManager = mock(DalManager.class);
        when(dalManager.getAllDefinitions()).thenReturn(List.of(
            new DalDefinitionEntry("broken", TestProductDal.class),
            new DalDefinitionEntry("products", TestProductDal.class)));
        doThrow(new IllegalStateException("boom")).when(dalManager).getServiceByName("broken");
        doReturn(new TestProductDal()).when(dalManager).getServiceByName("products");

        OpenAPI openApi = new OpenAPI().paths(new Paths());

        // A single misbehaving DAL is logged and skipped; the others are still documented.
        customizer(dalManager).customise(openApi);

        assertThat(openApi.getPaths()).containsKeys("/dal/v1/products", "/dal/v1/products/{id}");
        assertThat(openApi.getPaths().keySet()).noneMatch(path -> path.contains("broken"));
    }

    @Test
    void customise_leavesAnEmptyTagListUntouched() {
        DalManager dalManager = mock(DalManager.class);
        when(dalManager.getAllDefinitions())
            .thenReturn(List.of(new DalDefinitionEntry("products", TestProductDal.class)));
        doReturn(new TestProductDal()).when(dalManager).getServiceByName("products");

        OpenAPI openApi = new OpenAPI().paths(new Paths());
        openApi.setTags(new ArrayList<>());

        customizer(dalManager).customise(openApi);

        // Pruning is a no-op on an already-empty tag list: it stays an empty list, not nulled.
        assertThat(openApi.getTags()).isNotNull();
        assertThat(openApi.getTags()).isEmpty();
    }

    @Test
    void customise_dropsAnOrphanTagDespiteAnUntaggedOperation() {
        DalManager dalManager = mock(DalManager.class);
        when(dalManager.getAllDefinitions()).thenReturn(List.of());

        OpenAPI openApi = new OpenAPI().paths(new Paths());
        // A foreign path whose operation carries no tags contributes nothing to the used-tag set.
        openApi.getPaths().addPathItem("/custom", new PathItem().get(new Operation()));
        openApi.setTags(new ArrayList<>(List.of(new Tag().name("DAL API v1"))));

        customizer(dalManager).customise(openApi);

        assertThat(openApi.getTags()).isNull();
    }

    @Test
    void customise_keepsTheReferencedTagAndDropsTheOrphanOne() {
        DalManager dalManager = mock(DalManager.class);
        when(dalManager.getAllDefinitions())
            .thenReturn(List.of(new DalDefinitionEntry("products", TestProductDal.class)));
        doReturn(new TestProductDal()).when(dalManager).getServiceByName("products");

        OpenAPI openApi = new OpenAPI().paths(new Paths());
        openApi.setTags(new ArrayList<>(List.of(new Tag().name("Products"), new Tag().name("DAL API v1"))));

        customizer(dalManager).customise(openApi);

        // The per-DAL tag is referenced by the synthesized operations and survives; the orphan is
        // dropped, and the non-empty list is kept (not nulled).
        assertThat(openApi.getTags()).extracting(Tag::getName).containsExactly("Products");
    }

    @Test
    void customise_dropsTheOrphanControllerTag() {
        DalManager dalManager = mock(DalManager.class);
        when(dalManager.getAllDefinitions())
            .thenReturn(List.of(new DalDefinitionEntry("products", TestProductDal.class)));
        doReturn(new TestProductDal()).when(dalManager).getServiceByName("products");

        OpenAPI openApi = new OpenAPI().paths(new Paths());
        openApi.getPaths().addPathItem(GENERIC_COLLECTION, new PathItem().post(new Operation()));
        // The controller-level @Tag springdoc would add; it becomes orphaned once generic ops are removed.
        openApi.setTags(new ArrayList<>(List.of(new Tag().name("DAL API v1"))));

        customizer(dalManager).customise(openApi);

        assertThat(openApi.getTags()).isNullOrEmpty();
    }

    /**
     * Minimal stub DAL exposing the entity/id types the customizer introspects.
     */
    static class TestProductDal implements Dal<Product, Long> {

        @Override
        public Product create(Map<String, Object> properties) {
            return new Product();
        }

        @Override
        public Page<Product> read(@Nullable FilterNode filter, Pageable pageable) {
            return Page.empty();
        }

        @Override
        public Optional<Product> readOne(Long id) {
            return Optional.empty();
        }

        @Override
        public Optional<Product> update(Long id, Map<String, Object> properties) {
            return Optional.empty();
        }

        @Override
        public void delete(Long id) {
            // no-op
        }

        @Override
        public Class<Product> getEntityClass() {
            return Product.class;
        }

        @Override
        public Class<Long> getIdClass() {
            return Long.class;
        }
    }

    @DalWeb(operations = {DalOperationType.CREATE, DalOperationType.READ})
    static class AppendOnlyProductDal extends TestProductDal {
    }

    @DalWeb(operations = {})
    static class HiddenProductDal extends TestProductDal {
    }

    /**
     * Sample entity with a renamed property and a validation constraint.
     */
    @SuppressWarnings("unused")
    @Getter
    @Setter
    static class Product {

        private Long id;

        @NotBlank
        private String name;

        private BigDecimal price;

        @JsonProperty("cost_price")
        private BigDecimal costPrice;
    }
}
