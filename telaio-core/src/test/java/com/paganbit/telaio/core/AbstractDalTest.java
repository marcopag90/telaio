package com.paganbit.telaio.core;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.paganbit.telaio.core.beans.DalPropertyMerger;
import com.paganbit.telaio.core.exception.DalEntityNotFoundException;
import com.paganbit.telaio.core.exception.DalEntityValidationException;
import com.paganbit.telaio.core.exception.DalInvalidSortException;
import com.paganbit.telaio.core.json.JsonFieldNameSortRewriter;
import com.paganbit.telaio.core.json.JsonPropertyPathResolver;
import com.paganbit.telaio.core.transaction.DalTransactionPolicy;
import com.paganbit.telaio.core.transaction.FakeTransactionTemplate;
import com.paganbit.telaio.core.validation.DefaultDalValidator;
import com.turkraft.springfilter.builder.FilterBuilder;
import com.turkraft.springfilter.builder.StepWithResult;
import com.turkraft.springfilter.converter.FilterStringConverter;
import com.turkraft.springfilter.parser.node.FilterNode;
import jakarta.validation.Validator;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.convert.ConversionService;
import org.springframework.data.domain.*;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.beanvalidation.SpringValidatorAdapter;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for {@link AbstractDal}: the pipeline every operation runs (conversion or merge,
 * validation, transaction, hooks, {@code execute*} call) and the sort handling of {@code read},
 * independently of any backend.
 *
 * <p>This class is the reference for the project's unit-test pattern:</p>
 * <ul>
 *   <li>{@link TestEntityService} is a minimal concrete DAL whose {@code execute*} methods return
 *   canned results. The tests run against a Mockito spy of it, so one {@code execute*} or
 *   {@code finalize*} method can be stubbed or verified while the pipeline stays real.</li>
 *   <li>{@link FakeTransactionTemplate#spied()} runs transaction callbacks inline without a transaction
 *   manager, and still lets a test verify that an operation went through a transaction.</li>
 *   <li>With the {@code PER_CLASS} lifecycle the mocks are created once for the whole class, so
 *   {@link #setUp()} resets them and rebuilds the DAL before each test.</li>
 * </ul>
 */
@ExtendWith(MockitoExtension.class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class AbstractDalTest {

    @Mock
    private ConversionService mockConversionService;

    @Mock
    private DalPropertyMerger propertyMerger;

    @Mock
    private Validator mockValidator;

    @Mock
    private SpringValidatorAdapter mockValidatorAdapter;

    @Mock
    private FilterBuilder mockFilterBuilder;

    @Mock
    private FilterNode mockFilterNode;

    @Mock
    private StepWithResult mockStepWithResult;

    @Mock
    private FilterStringConverter mockFilterStringConverter;

    @Mock
    private PlatformTransactionManager mockTransactionManager;

    @Mock
    private DalTransactionPolicy mockTransactionPolicy;

    private final ObjectMapper objectMapper = JsonMapper.builder().build();
    private final TransactionTemplate spiedTransactionTemplate = FakeTransactionTemplate.spied();
    private TestEntityService service;
    private TestEntityService spiedService;

    @BeforeEach
    void setUp() {
        Mockito.reset(
            mockConversionService,
            propertyMerger,
            mockValidator,
            mockValidatorAdapter,
            mockFilterBuilder,
            mockFilterNode,
            mockStepWithResult,
            mockFilterStringConverter,
            mockTransactionManager,
            mockTransactionPolicy,
            spiedTransactionTemplate
        );

        service = new TestEntityService();
        service.setObjectMapper(objectMapper);
        JsonPropertyPathResolver testPathResolver = new JsonPropertyPathResolver(objectMapper);
        service.setSortRewriter(new JsonFieldNameSortRewriter(testPathResolver));
        service.setDalValidator(new DefaultDalValidator(new SpringValidatorAdapter(mockValidator), testPathResolver));
        service.setPropertyMerger(propertyMerger);
        service.setFilterBuilder(mockFilterBuilder);
        service.setFilterStringConverter(mockFilterStringConverter);
        service.setTransactionManager(mockTransactionManager);
        service.setTransactionPolicy(mockTransactionPolicy);
        service.afterPropertiesSet();

        spiedService = spy(service);
    }

    @Test
    void constructor_resolvesEntityAndIdClassesFromTypeArguments() {
        assertEquals(TestEntity.class, service.getEntityClass());
        assertEquals(Long.class, service.getIdClass());
    }

    @Test
    void finalizeTransaction_buildsTheTemplateFromTheGivenDefinition() {
        final var transactionDefinition = new DefaultTransactionDefinition();
        transactionDefinition.setReadOnly(true);

        final var template = service.finalizeTransaction(mockTransactionManager, transactionDefinition);

        assertNotNull(template);
        assertEquals(transactionDefinition.isReadOnly(), template.isReadOnly());
    }

    @Test
    void getters_returnTheInjectedCollaborators() {
        assertEquals(objectMapper, service.getObjectMapper());
        assertEquals(propertyMerger, service.getPropertyMerger());
        assertNotNull(service.getDalValidator());
        assertEquals(mockFilterBuilder, service.getFilterBuilder());
        assertEquals(mockFilterStringConverter, service.getFilterStringConverter());
        assertEquals(mockTransactionManager, service.getTransactionManager());
        assertEquals(mockTransactionPolicy, service.getTransactionPolicy());
    }

    @Nested
    class FilterLogicTests {

        @Test
        void defaultFilter_returnsNullByDefault() {
            assertNull(service.defaultFilter());
        }

        @Test
        void combineWithDefaultFilter_withNoFilterAtAll_returnsNull() {
            assertNull(service.combineWithDefaultFilter(null));
        }

        @Test
        void combineWithDefaultFilter_withOnlyTheCallersFilter_buildsFromIt() {
            when(mockFilterBuilder.from(any())).thenReturn(mockStepWithResult);
            when(mockStepWithResult.get()).thenReturn(mockFilterNode);
            when(mockFilterBuilder.and(anyList())).thenReturn(mockStepWithResult);

            service.combineWithDefaultFilter(mockFilterNode);

            verify(mockFilterBuilder, times(1)).from(mockFilterNode);
            verify(mockStepWithResult, times(1)).get();
        }

        @Test
        void combineWithDefaultFilter_withDefaultFilterEnabled_combinesBoth() {
            final FilterNode defaultFilterNode = mock();
            service.defaultFilterNode = defaultFilterNode;
            when(mockFilterBuilder.from(any())).thenReturn(mockStepWithResult);
            when(mockStepWithResult.get()).thenReturn(mockFilterNode);
            when(mockFilterBuilder.and(anyList())).thenReturn(mockStepWithResult);

            final var result = service.combineWithDefaultFilter(mockFilterNode);

            assertNotNull(result);
            verify(mockFilterBuilder, times(1)).from(mockFilterNode);
            verify(mockFilterBuilder, times(1)).from(defaultFilterNode);
            verify(mockFilterBuilder, times(1)).and(anyList());
            verify(mockStepWithResult, times(1)).get();
        }
    }

    @Nested
    class CreateTests {

        @Test
        void create_withValidProperties_persistsAndRunsHooksInsideTheTransaction() {
            Map<String, Object> input = Map.of("id", 1L, "name", "Hello");

            when(mockTransactionPolicy.forCreate()).thenReturn(new DefaultTransactionDefinition());
            doReturn(spiedTransactionTemplate).when(spiedService).finalizeTransaction(
                any(PlatformTransactionManager.class),
                any(DefaultTransactionDefinition.class)
            );

            TestEntity result = spiedService.create(input);

            assertEquals(1L, result.id);
            assertEquals("Hello", result.name);
            verify(spiedTransactionTemplate, times(1)).execute(any());
            verify(spiedService, times(1)).finalizeBeforeCreate(any());
            verify(spiedService, times(1)).finalizeAfterCreate(any());
        }

        @Test
        @SuppressWarnings("squid:S5778")
        void create_whenValidationFails_throwsDalEntityValidationException() {
            doAnswer(invocation -> {
                throw new DalEntityValidationException(List.of());
            }).when(mockValidatorAdapter).validate(any(TestEntity.class), any(BeanPropertyBindingResult.class));
            service.setDalValidator(new DefaultDalValidator(
                mockValidatorAdapter, new JsonPropertyPathResolver(objectMapper)));

            assertThrows(DalEntityValidationException.class, () -> service.create(Map.of()));
        }
    }

    @Nested
    class ReadTests {

        @Test
        void read_withFilterAndPagination_returnsThePageAndFinalizesEachEntity() {
            final var pageable = PageRequest.of(0, 10, Sort.by("name"));
            final var pageResult = new PageImpl<>(List.of(new TestEntity(), pageable, 1));

            doReturn(mockFilterNode).when(spiedService).combineWithDefaultFilter(mockFilterNode);
            doReturn(pageResult).when(spiedService).executeRead(mockFilterNode, pageable);
            doReturn(spiedTransactionTemplate).when(spiedService).finalizeTransaction(
                any(PlatformTransactionManager.class),
                any(DefaultTransactionDefinition.class)
            );
            when(mockTransactionPolicy.forRead()).thenReturn(new DefaultTransactionDefinition());

            Page<TestEntity> page = spiedService.read(mockFilterNode, pageable);

            assertEquals(pageResult, page);
            verify(spiedTransactionTemplate, times(1)).execute(any());
            verify(spiedService, times(1)).combineWithDefaultFilter(mockFilterNode);
            verify(spiedService, times(1)).executeRead(any(FilterNode.class), eq(pageable));
            verify(spiedService, times(1)).finalizeAfterRead(any(TestEntity.class));
        }

        @Test
        void read_withEmptyResult_doesNotCallFinalizeAfterRead() {
            final var pageable = PageRequest.of(0, 10, Sort.by("name"));
            final var pageResult = new PageImpl<TestEntity>(List.of(), pageable, 0);

            doReturn(mockFilterNode).when(spiedService).combineWithDefaultFilter(mockFilterNode);
            doReturn(pageResult).when(spiedService).executeRead(mockFilterNode, pageable);
            doReturn(spiedTransactionTemplate).when(spiedService).finalizeTransaction(
                any(PlatformTransactionManager.class),
                any(DefaultTransactionDefinition.class)
            );
            when(mockTransactionPolicy.forRead()).thenReturn(new DefaultTransactionDefinition());

            Page<TestEntity> page = spiedService.read(mockFilterNode, pageable);

            assertEquals(pageResult, page);
            verify(spiedTransactionTemplate, times(1)).execute(any());
            verify(spiedService, times(1)).combineWithDefaultFilter(mockFilterNode);
            verify(spiedService, times(1)).executeRead(any(FilterNode.class), eq(pageable));
            verify(spiedService, never()).finalizeAfterRead(any(TestEntity.class));
        }

        @Test
        void read_withUnsortedPageable_appliesDefaultSort() {
            final var unsortedPageable = PageRequest.of(0, 10);
            final var defaultSort = Sort.by(Sort.Direction.ASC, "id");
            final var sortedPageable = PageRequest.of(0, 10, defaultSort);
            final var pageResult = new PageImpl<TestEntity>(List.of(), sortedPageable, 0);

            doReturn(mockFilterNode).when(spiedService).combineWithDefaultFilter(mockFilterNode);
            doReturn(pageResult).when(spiedService).executeRead(mockFilterNode, sortedPageable);
            doReturn(spiedTransactionTemplate).when(spiedService).finalizeTransaction(
                any(PlatformTransactionManager.class),
                any(DefaultTransactionDefinition.class)
            );
            when(mockTransactionPolicy.forRead()).thenReturn(new DefaultTransactionDefinition());

            spiedService.read(mockFilterNode, unsortedPageable);

            verify(spiedService, times(1)).executeRead(any(FilterNode.class), eq(sortedPageable));
        }

        @Test
        void read_withSortedPageable_doesNotOverrideSort() {
            final var sortedPageable = PageRequest.of(0, 10, Sort.by("name"));
            final var pageResult = new PageImpl<TestEntity>(List.of(), sortedPageable, 0);

            doReturn(mockFilterNode).when(spiedService).combineWithDefaultFilter(mockFilterNode);
            doReturn(pageResult).when(spiedService).executeRead(mockFilterNode, sortedPageable);
            doReturn(spiedTransactionTemplate).when(spiedService).finalizeTransaction(
                any(PlatformTransactionManager.class),
                any(DefaultTransactionDefinition.class)
            );
            when(mockTransactionPolicy.forRead()).thenReturn(new DefaultTransactionDefinition());

            spiedService.read(mockFilterNode, sortedPageable);

            verify(spiedService, times(1)).executeRead(any(FilterNode.class), eq(sortedPageable));
        }

        @Test
        void read_withJsonNamedSort_rewritesToJavaPropertyAndValidatesIt() {
            final var wireNamedPageable = PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "legacy_code"));
            final var rewrittenPageable = PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "code"));
            final var pageResult = new PageImpl<TestEntity>(List.of(), rewrittenPageable, 0);

            doReturn(mockFilterNode).when(spiedService).combineWithDefaultFilter(mockFilterNode);
            doReturn(pageResult).when(spiedService).executeRead(mockFilterNode, rewrittenPageable);
            doReturn(spiedTransactionTemplate).when(spiedService).finalizeTransaction(
                any(PlatformTransactionManager.class),
                any(DefaultTransactionDefinition.class)
            );
            when(mockTransactionPolicy.forRead()).thenReturn(new DefaultTransactionDefinition());

            spiedService.read(mockFilterNode, wireNamedPageable);

            verify(spiedService, times(1)).validateSortProperty("code");
            verify(spiedService, times(1)).executeRead(any(FilterNode.class), eq(rewrittenPageable));
        }

        @Test
        void read_withMultiOrderSort_validatesEveryProperty() {
            final var pageable = PageRequest.of(0, 10, Sort.by("name").and(Sort.by("legacy_code")));
            final var pageResult = new PageImpl<TestEntity>(List.of(), pageable, 0);

            doReturn(mockFilterNode).when(spiedService).combineWithDefaultFilter(mockFilterNode);
            doReturn(pageResult).when(spiedService).executeRead(eq(mockFilterNode), any(Pageable.class));
            doReturn(spiedTransactionTemplate).when(spiedService).finalizeTransaction(
                any(PlatformTransactionManager.class),
                any(DefaultTransactionDefinition.class)
            );
            when(mockTransactionPolicy.forRead()).thenReturn(new DefaultTransactionDefinition());

            spiedService.read(mockFilterNode, pageable);

            verify(spiedService, times(1)).validateSortProperty("name");
            verify(spiedService, times(1)).validateSortProperty("code");
        }

        @Test
        void read_withUnknownSortProperty_rejectsBeforeExecutingTheRead() {
            final var pageable = PageRequest.of(0, 10, Sort.by("nope"));

            doReturn(mockFilterNode).when(spiedService).combineWithDefaultFilter(mockFilterNode);
            doReturn(spiedTransactionTemplate).when(spiedService).finalizeTransaction(
                any(PlatformTransactionManager.class),
                any(DefaultTransactionDefinition.class)
            );
            when(mockTransactionPolicy.forRead()).thenReturn(new DefaultTransactionDefinition());

            assertThrows(DalInvalidSortException.class, () -> spiedService.read(mockFilterNode, pageable));

            verify(spiedService, never()).validateSortProperty(any());
            verify(spiedService, never()).executeRead(any(), any());
        }

        @Test
        void read_whenBackendRejectsASortProperty_propagatesBeforeExecutingTheRead() {
            final var pageable = PageRequest.of(0, 10, Sort.by("name"));

            doReturn(mockFilterNode).when(spiedService).combineWithDefaultFilter(mockFilterNode);
            doReturn(spiedTransactionTemplate).when(spiedService).finalizeTransaction(
                any(PlatformTransactionManager.class),
                any(DefaultTransactionDefinition.class)
            );
            when(mockTransactionPolicy.forRead()).thenReturn(new DefaultTransactionDefinition());
            doThrow(DalInvalidSortException.notSortable("name"))
                .when(spiedService).validateSortProperty("name");

            assertThrows(DalInvalidSortException.class, () -> spiedService.read(mockFilterNode, pageable));

            verify(spiedService, never()).executeRead(any(), any());
        }

        @Test
        void read_withUnsortedPageable_doesNotValidateTheDefaultSort() {
            final var unsortedPageable = PageRequest.of(0, 10);
            final var sortedPageable = PageRequest.of(0, 10, Sort.by(Sort.Direction.ASC, "id"));
            final var pageResult = new PageImpl<TestEntity>(List.of(), sortedPageable, 0);

            doReturn(mockFilterNode).when(spiedService).combineWithDefaultFilter(mockFilterNode);
            doReturn(pageResult).when(spiedService).executeRead(mockFilterNode, sortedPageable);
            doReturn(spiedTransactionTemplate).when(spiedService).finalizeTransaction(
                any(PlatformTransactionManager.class),
                any(DefaultTransactionDefinition.class)
            );
            when(mockTransactionPolicy.forRead()).thenReturn(new DefaultTransactionDefinition());

            spiedService.read(mockFilterNode, unsortedPageable);

            // The DAL's own defaultSort() is framework-supplied: never rewritten, never validated.
            verify(spiedService, never()).validateSortProperty(any());
        }

        @Test
        void read_withUnpagedSortedPageable_rewritesAndStaysUnpaged() {
            final var unpagedSorted = Pageable.unpaged(Sort.by("legacy_code"));
            final var pageResult = new PageImpl<TestEntity>(List.of());

            doReturn(mockFilterNode).when(spiedService).combineWithDefaultFilter(mockFilterNode);
            doReturn(pageResult).when(spiedService).executeRead(eq(mockFilterNode), any(Pageable.class));
            doReturn(spiedTransactionTemplate).when(spiedService).finalizeTransaction(
                any(PlatformTransactionManager.class),
                any(DefaultTransactionDefinition.class)
            );
            when(mockTransactionPolicy.forRead()).thenReturn(new DefaultTransactionDefinition());

            spiedService.read(mockFilterNode, unpagedSorted);

            final var pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
            verify(spiedService, times(1)).executeRead(any(FilterNode.class), pageableCaptor.capture());
            assertFalse(pageableCaptor.getValue().isPaged());
            assertEquals(Sort.by("code"), pageableCaptor.getValue().getSort());
        }

        @Test
        void read_withUnpagedUnsortedPageable_appliesDefaultSortAndStaysUnpaged() {
            // Pins the unpaged branch of applyDefaultSort: the old code called getPageNumber()/getPageSize()
            // on the unpaged pageable, which throws UnsupportedOperationException.
            final var pageResult = new PageImpl<TestEntity>(List.of());

            doReturn(mockFilterNode).when(spiedService).combineWithDefaultFilter(mockFilterNode);
            doReturn(pageResult).when(spiedService).executeRead(eq(mockFilterNode), any(Pageable.class));
            doReturn(spiedTransactionTemplate).when(spiedService).finalizeTransaction(
                any(PlatformTransactionManager.class),
                any(DefaultTransactionDefinition.class)
            );
            when(mockTransactionPolicy.forRead()).thenReturn(new DefaultTransactionDefinition());

            spiedService.read(mockFilterNode, Pageable.unpaged());

            final var pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
            verify(spiedService, times(1)).executeRead(any(FilterNode.class), pageableCaptor.capture());
            assertFalse(pageableCaptor.getValue().isPaged());
            assertEquals(Sort.by(Sort.Direction.ASC, "id"), pageableCaptor.getValue().getSort());
            verify(spiedService, never()).validateSortProperty(any());
        }

        @Test
        void read_whenTheRewriteIsAnIdentity_keepsTheCallersPageableInstance() {
            // A custom Pageable implementation may carry offset semantics PageRequest cannot express:
            // when no property was renamed, the caller's instance must pass through untouched.
            final var pageable = PageRequest.of(2, 5, Sort.by("name"));
            final var pageResult = new PageImpl<TestEntity>(List.of(), pageable, 0);

            doReturn(mockFilterNode).when(spiedService).combineWithDefaultFilter(mockFilterNode);
            doReturn(pageResult).when(spiedService).executeRead(eq(mockFilterNode), any(Pageable.class));
            doReturn(spiedTransactionTemplate).when(spiedService).finalizeTransaction(
                any(PlatformTransactionManager.class),
                any(DefaultTransactionDefinition.class)
            );
            when(mockTransactionPolicy.forRead()).thenReturn(new DefaultTransactionDefinition());

            spiedService.read(mockFilterNode, pageable);

            final var pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
            verify(spiedService, times(1)).executeRead(any(FilterNode.class), pageableCaptor.capture());
            assertSame(pageable, pageableCaptor.getValue());
        }
    }

    @Nested
    class ReadOneTests {

        @Test
        void readOne_withEmptyResult_doesNotCallFinalizeAfterReadOne() {
            Long id = 1L;

            doReturn(spiedTransactionTemplate).when(spiedService).finalizeTransaction(
                any(PlatformTransactionManager.class),
                any(DefaultTransactionDefinition.class)
            );
            when(mockTransactionPolicy.forReadOne()).thenReturn(new DefaultTransactionDefinition());

            Optional<TestEntity> result = spiedService.readOne(id);

            assertEquals(Optional.empty(), result, "Expected readOne to return empty Optional");
            verify(spiedTransactionTemplate, times(1)).execute(any());
            verify(spiedService, times(1)).executeReadOne(id);
            verify(spiedService, never()).finalizeAfterReadOne(any());
        }

        @Test
        void readOne_withEntityFound_callsFinalizeAfterReadOne() {
            Long id = 1L;

            doReturn(spiedTransactionTemplate).when(spiedService).finalizeTransaction(
                any(PlatformTransactionManager.class),
                any(DefaultTransactionDefinition.class)
            );
            when(mockTransactionPolicy.forReadOne()).thenReturn(new DefaultTransactionDefinition());

            spiedService.simulateEmptyResult = false;
            Optional<TestEntity> result = spiedService.readOne(id);

            assertTrue(result.isPresent(), "Expected readOne to return a non-empty Optional");
            verify(spiedTransactionTemplate, times(1)).execute(any());
            verify(spiedService, times(1)).executeReadOne(id);
            verify(spiedService, times(1)).finalizeAfterReadOne(any(TestEntity.class));

            spiedService.simulateEmptyResult = true;
        }
    }

    @Nested
    class UpdateTests {

        @Test
        @SuppressWarnings("squid:S5778")
        void update_whenEntityIsMissingOrHidden_throwsNotFoundBeforeAnyWork() {
            when(spiedService.executeReadOne(1L)).thenReturn(Optional.empty());

            assertThrows(DalEntityNotFoundException.class, () -> spiedService.update(1L, Map.of()));

            verify(propertyMerger, never()).merge(any(), any());
            verify(spiedService, never()).validate(any());
            verify(spiedTransactionTemplate, never()).execute(any());
        }

        @Test
        void update_withExistingEntity_persistsRunsHooksAndReadsBack() {
            Long id = 1L;
            TestEntity existingEntity = new TestEntity();
            existingEntity.id = id;
            Map<String, Object> properties = Map.of();

            doReturn(spiedTransactionTemplate).when(spiedService).finalizeTransaction(
                any(PlatformTransactionManager.class),
                any(DefaultTransactionDefinition.class)
            );
            when(mockTransactionPolicy.forReadOne()).thenReturn(new DefaultTransactionDefinition());
            when(mockTransactionPolicy.forUpdate()).thenReturn(new DefaultTransactionDefinition());
            doNothing().when(propertyMerger).merge(properties, existingEntity);
            doNothing().when(spiedService).validate(existingEntity);
            when(spiedService.executeReadOne(id)).thenReturn(Optional.of(existingEntity));

            TestEntity updatedEntity = spiedService.update(id, properties).orElse(null);

            assertNotNull(updatedEntity);
            assertEquals(id, updatedEntity.id);

            verify(spiedTransactionTemplate, times(2)).execute(any());
            verify(spiedService, times(1)).finalizeBeforeUpdate(any(TestEntity.class));
            verify(spiedService, times(1)).finalizeAfterUpdate(any(TestEntity.class));
            verify(spiedService, times(1)).finalizeAfterReadOne(any(TestEntity.class));
        }
    }

    @Nested
    class DeleteTests {

        @Test
        void delete_withExistingEntity_removesItAndRunsHooksInsideTheTransaction() {
            Long id = 1L;

            doReturn(spiedTransactionTemplate).when(spiedService).finalizeTransaction(
                any(PlatformTransactionManager.class),
                any(DefaultTransactionDefinition.class)
            );
            when(mockTransactionPolicy.forDelete()).thenReturn(new DefaultTransactionDefinition());

            spiedService.simulateEmptyResult = false;
            spiedService.delete(id);
            spiedService.simulateEmptyResult = true;

            verify(spiedTransactionTemplate, times(1)).execute(any());
            verify(spiedService, times(1)).executeReadOne(id);
            verify(spiedService, times(1)).finalizeBeforeDelete(any(TestEntity.class));
            verify(spiedService, times(1)).executeDelete(any(TestEntity.class));
            verify(spiedService, times(1)).finalizeAfterDelete(any(TestEntity.class));
        }

        @Test
        void delete_whenEntityIsMissingOrHidden_throwsNotFoundInsideTheTransaction() {
            // executeReadOne is the single defaultFilter enforcement point for by-id operations:
            // an entity hidden by the filter resolves to empty, exactly like a missing one
            // (simulateEmptyResult is true by default). The visibility pre-check runs INSIDE the
            // delete transaction, so the transaction template is exercised even on the miss.
            doReturn(spiedTransactionTemplate).when(spiedService).finalizeTransaction(
                any(PlatformTransactionManager.class),
                any(DefaultTransactionDefinition.class)
            );
            when(mockTransactionPolicy.forDelete()).thenReturn(new DefaultTransactionDefinition());

            assertThrows(DalEntityNotFoundException.class, () -> spiedService.delete(1L));

            verify(spiedService, times(1)).executeReadOne(1L);
            verify(spiedService, never()).finalizeBeforeDelete(any());
            verify(spiedService, never()).executeDelete(any(TestEntity.class));
            verify(spiedService, never()).finalizeAfterDelete(any());
        }
    }


    /**
     * Entity under test. {@code code} travels on the wire as {@code legacy_code}, so the sort rewrite
     * from JSON names to Java names can be observed.
     */
    static class TestEntity {
        @Nullable
        public Long id;
        @Nullable
        public String name;
        @Nullable
        @JsonProperty("legacy_code")
        public String code;
    }

    /**
     * Minimal concrete DAL with canned backend behavior. {@code simulateEmptyResult} drives
     * {@link #executeReadOne}: empty by default, which stands for a missing or hidden entity.
     * {@code defaultFilterNode} is what {@link #defaultFilter()} returns; when {@code null}, the
     * inherited default applies.
     */
    static class TestEntityService extends AbstractDal<TestEntity, Long> {

        boolean simulateEmptyResult = true;

        @Nullable
        FilterNode defaultFilterNode;

        TestEntityService() {

        }

        @Override
        @Nullable
        protected FilterNode defaultFilter() {
            return defaultFilterNode != null ? defaultFilterNode : super.defaultFilter();
        }

        @Override
        protected Sort defaultSort() {
            return Sort.by(Sort.Direction.ASC, "id");
        }

        @Override
        protected TestEntity executeCreate(TestEntity entity) {
            return entity;
        }

        @Override
        protected Page<TestEntity> executeRead(@Nullable FilterNode filter, Pageable pageable) {
            return mock();
        }

        @Override
        protected Optional<TestEntity> executeReadOne(Long id) {
            if (simulateEmptyResult) {
                return Optional.empty();
            }
            return Optional.of(new TestEntity());
        }

        @Override
        protected TestEntity executeUpdate(TestEntity entity) {
            return entity;
        }

        @Override
        protected void executeDelete(TestEntity entity) {
            //noop
        }
    }
}
