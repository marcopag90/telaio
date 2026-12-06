package com.paganbit.telaio.showcase.dal.employee;

import com.paganbit.telaio.jpa.JpaDalRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;

import java.util.Optional;

/**
 * Repository of {@link Employee}.
 */
public interface EmployeeRepository extends JpaDalRepository<Employee, Long> {

    /**
     * {@inheritDoc} The department is loaded with the {@code Employee.withDepartment} entity graph.
     */
    @EntityGraph("Employee.withDepartment")
    @Override
    Optional<Employee> findOne(Specification<Employee> spec);

    /**
     * {@inheritDoc} The department is loaded with the {@code Employee.withDepartment} entity graph.
     */
    @EntityGraph("Employee.withDepartment")
    @Override
    Page<Employee> findAll(Specification<Employee> spec, Pageable pageable);
}
