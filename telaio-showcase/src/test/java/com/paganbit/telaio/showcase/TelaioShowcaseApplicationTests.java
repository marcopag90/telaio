package com.paganbit.telaio.showcase;

import com.paganbit.telaio.core.Dal;
import com.paganbit.telaio.core.adapter.DalOperationAdapter;
import com.paganbit.telaio.core.adapter.DalOperationAdapterRegistry;
import com.paganbit.telaio.core.annotation.DalService;
import com.paganbit.telaio.core.registry.DalManager;
import com.paganbit.telaio.showcase.dal.announcement.AnnouncementDalService;
import com.paganbit.telaio.showcase.dal.announcement.AnnouncementRepository;
import com.paganbit.telaio.showcase.dal.notification.NotificationDalService;
import com.paganbit.telaio.showcase.dal.notification.NotificationRepository;
import com.paganbit.telaio.showcase.dal.product.ProductPriceHistoryRepository;
import com.paganbit.telaio.web.channel.DalChannels;
import com.turkraft.springfilter.parser.node.FilterNode;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.MongoTransactionManager;
import org.springframework.orm.jpa.JpaTransactionManager;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Integration tests for the showcase application: the DALs are registered and their adapters assembled, the
 * two stores coexist with their own transaction managers, and a DAL without {@code @DalSecurity} is open.
 */
@SpringBootTest(properties = "spring.docker.compose.enabled=false")
@Import(TestcontainersConfiguration.class)
class TelaioShowcaseApplicationTests {

    @Autowired
    private ApplicationContext context;

    @Autowired
    private DalManager dalManager;

    @Autowired
    private DalOperationAdapterRegistry adapterRegistry;

    @Autowired
    private AnnouncementDalService announcementDal;

    @Autowired
    private NotificationDalService notificationDal;

    @Test
    void articlesDal_isRegistered() {
        assertNotNull(dalManager.getDefinitionByName("articles"));
    }

    @Test
    void productsDal_isRegistered() {
        assertNotNull(dalManager.getDefinitionByName("products"));
    }

    @Test
    void announcementsDal_isRegistered() {
        assertNotNull(dalManager.getDefinitionByName("announcements"));
    }

    @Test
    void employeesDal_isRegistered() {
        assertNotNull(dalManager.getDefinitionByName("employees"));
    }

    @Test
    void departmentsDal_isRegistered() {
        assertNotNull(dalManager.getDefinitionByName("departments"));
    }

    @Test
    void notificationsDal_isRegistered() {
        assertNotNull(dalManager.getDefinitionByName("notifications"));
    }

    @Test
    void operationAdapters_areAssembled() {
        assertNotNull(adapterRegistry.get(DalChannels.REST, "articles"));
        assertNotNull(adapterRegistry.get(DalChannels.REST, "products"));
        assertNotNull(adapterRegistry.get(DalChannels.REST, "announcements"));
        assertNotNull(adapterRegistry.get(DalChannels.REST, "employees"));
        assertNotNull(adapterRegistry.get(DalChannels.REST, "departments"));
        assertNotNull(adapterRegistry.get(DalChannels.REST, "notifications"));
    }

    /**
     * The scoped repository scans register the Telaio JPA, the plain Spring Data JPA, and the MongoDB
     * repositories.
     */
    @Test
    void repositoryScans_registerBothStores() {
        assertNotNull(context.getBean(AnnouncementRepository.class));
        assertNotNull(context.getBean(ProductPriceHistoryRepository.class));
        assertNotNull(context.getBean(NotificationRepository.class));
    }

    /**
     * The JPA DALs use the {@code JpaTransactionManager}, and the MongoDB DAL the
     * {@code MongoTransactionManager}.
     */
    @Test
    void backends_useTwoTransactionManagers() {
        assertInstanceOf(JpaTransactionManager.class, announcementDal.getTransactionManager());
        assertInstanceOf(MongoTransactionManager.class, notificationDal.getTransactionManager());
    }

    @Test
    void dalWithoutSecurity_permitsByDefault() {
        DalOperationAdapter<Object> adapter = adapterRegistry.get(DalChannels.REST, "widgets");

        Map<String, Object> props = Map.of("name", "w");
        // A DAL declared without @DalSecurity is open by default (PermitAll fallback), so the
        // operation proceeds instead of being denied.
        assertDoesNotThrow(() -> adapter.create(props));
    }

    @TestConfiguration
    static class WidgetTestConfiguration {

        @Bean("widgets")
        WidgetDalService widgets() {
            return new WidgetDalService();
        }
    }

    @DalService(name = "widgets")
    static class WidgetDalService implements Dal<Object, Long> {

        @Override
        public Object create(Map<String, Object> properties) {
            return properties;
        }

        @Override
        public Page<Object> read(@Nullable FilterNode filter, Pageable pageable) {
            return Page.empty();
        }

        @Override
        public Optional<Object> readOne(Long id) {
            return Optional.empty();
        }

        @Override
        public Optional<Object> update(Long id, Map<String, Object> properties) {
            return Optional.empty();
        }

        @Override
        public void delete(Long id) {
            // noop
        }

        @Override
        public Class<Object> getEntityClass() {
            return Object.class;
        }

        @Override
        public Class<Long> getIdClass() {
            return Long.class;
        }
    }
}
