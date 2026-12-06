package com.paganbit.telaio.showcase.config;

import com.paganbit.telaio.showcase.dal.DalPackage;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FilterType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

/**
 * JPA configuration of the showcase: auditing, and a repository scan limited to the {@link JpaRepository}
 * subtypes under {@link DalPackage}.
 */
// Explicit include filters bypass the strict multi-store matching, so the scan reports no MongoDB
// candidate; JpaRepository rather than JpaDalRepository, since plain repositories live there too
@Configuration
@EnableJpaAuditing
@EnableJpaRepositories(
    basePackageClasses = DalPackage.class,
    includeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = JpaRepository.class))
public class JpaConfiguration {
}
