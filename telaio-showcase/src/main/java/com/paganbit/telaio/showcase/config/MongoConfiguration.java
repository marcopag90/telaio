package com.paganbit.telaio.showcase.config;

import com.paganbit.telaio.mongo.MongoDal;
import com.paganbit.telaio.showcase.dal.DalPackage;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FilterType;
import org.springframework.data.mongodb.MongoDatabaseFactory;
import org.springframework.data.mongodb.MongoTransactionManager;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.config.EnableMongoRepositories;

/**
 * MongoDB configuration of the showcase: a repository scan limited to the {@link MongoRepository} subtypes
 * under {@link DalPackage}, and the transaction manager of the MongoDB DALs.
 */
@Configuration
@EnableMongoRepositories(
    basePackageClasses = DalPackage.class,
    includeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = MongoRepository.class))
public class MongoConfiguration {

    // Not a default candidate: a plain MongoTransactionManager would stop Spring Boot from creating the
    // JpaTransactionManager, and the JPA DALs would bind to this one
    @Bean(name = MongoDal.TRANSACTION_MANAGER_BEAN_NAME, defaultCandidate = false)
    MongoTransactionManager mongoTransactionManager(MongoDatabaseFactory factory) {
        return new MongoTransactionManager(factory);
    }
}
