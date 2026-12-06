package com.paganbit.telaio.mongo.autoconfigure;

import com.paganbit.telaio.core.autoconfigure.TelaioCoreAutoConfiguration;
import com.paganbit.telaio.core.json.JsonPropertyPathResolver;
import com.paganbit.telaio.core.transaction.PassThroughTransactionManager;
import com.paganbit.telaio.introspection.SimpleTypeContributor;
import com.paganbit.telaio.mongo.MongoDal;
import com.paganbit.telaio.mongo.filter.JsonAwareFilterQueryConverter;
import com.paganbit.telaio.mongo.jackson.ObjectIdJacksonModule;
import com.turkraft.springfilter.converter.FilterQueryConverter;
import com.turkraft.springfilter.converter.FilterQueryConverterImpl;
import com.turkraft.springfilter.converter.FilterStringConverter;
import org.bson.types.ObjectId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.data.mongodb.autoconfigure.DataMongoAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.data.mongodb.MongoTransactionManager;
import org.springframework.data.mongodb.core.MongoOperations;
import org.springframework.transaction.PlatformTransactionManager;

import java.util.Set;

/**
 * {@link EnableAutoConfiguration Autoconfiguration} of telaio-mongo.
 *
 * <p>Active with Spring Data MongoDB and Spring Filter on the classpath. Registers the
 * {@link JsonAwareFilterQueryConverter} as the primary {@link FilterQueryConverter}, the transaction
 * manager named {@link MongoDal#TRANSACTION_MANAGER_BEAN_NAME}, the {@link ObjectIdJacksonModule}, and the
 * {@link ObjectId} simple-type contribution.</p>
 *
 * @author Marco Pagan
 * @since 2.0.0
 */
@AutoConfiguration(
    after = {
        TelaioCoreAutoConfiguration.class,
        DataMongoAutoConfiguration.class,
        FilterQueryConverterImpl.class
    }
)
@ConditionalOnClass({MongoOperations.class, FilterQueryConverter.class})
public class TelaioMongoAutoConfiguration {

    private static final Logger log = LoggerFactory.getLogger(TelaioMongoAutoConfiguration.class);

    /**
     * The Jackson module mapping {@link ObjectId} to its hexadecimal string form.
     */
    @Bean
    @ConditionalOnMissingBean
    ObjectIdJacksonModule telaioObjectIdJacksonModule() {
        return new ObjectIdJacksonModule();
    }

    /**
     * The contribution of {@link ObjectId} to the simple types, whose identifiers travel as their string form.
     */
    @Bean
    SimpleTypeContributor telaioMongoSimpleTypeContributor() {
        return () -> Set.of(ObjectId.class);
    }

    /**
     * The primary converter, registered when the converter of Spring Filter is present and no other
     * converter bean is declared.
     *
     * @param delegate              the converter of Spring Filter
     * @param filterStringConverter the parser of the string filters
     * @param pathResolver          the resolver of the JSON names of the properties
     * @param mongoOperations       the template, whose mapping context tells which properties are stored
     * @return the converter
     */
    @Bean
    @Primary
    @ConditionalOnBean(FilterQueryConverterImpl.class)
    @ConditionalOnMissingBean(value = FilterQueryConverter.class, ignored = FilterQueryConverterImpl.class)
    FilterQueryConverter jsonAwareFilterQueryConverter(
        FilterQueryConverterImpl delegate,
        FilterStringConverter filterStringConverter,
        JsonPropertyPathResolver pathResolver,
        MongoOperations mongoOperations
    ) {
        return new JsonAwareFilterQueryConverter(
            delegate,
            filterStringConverter,
            pathResolver,
            mongoOperations.getConverter().getMappingContext()
        );
    }

    /**
     * The transaction manager of the Mongo DALs: the single {@link MongoTransactionManager} bean, or a
     * {@link PassThroughTransactionManager}. Not a default candidate for by-type injection.
     */
    @Bean(name = MongoDal.TRANSACTION_MANAGER_BEAN_NAME, defaultCandidate = false)
    @ConditionalOnMissingBean(name = MongoDal.TRANSACTION_MANAGER_BEAN_NAME)
    PlatformTransactionManager telaioMongoTransactionManager(
        ObjectProvider<MongoTransactionManager> mongoTransactionManager
    ) {
        PlatformTransactionManager userDeclared = mongoTransactionManager.getIfUnique();
        if (userDeclared != null) {
            return userDeclared;
        }
        if (mongoTransactionManager.stream().findAny().isPresent()) {
            log.warn("Multiple MongoTransactionManager beans found: falling back to the no-op "
                + "transaction manager for Mongo DALs. Declare a PlatformTransactionManager bean "
                + "named '{}' to resolve the ambiguity.", MongoDal.TRANSACTION_MANAGER_BEAN_NAME);
        }
        return new PassThroughTransactionManager();
    }
}
