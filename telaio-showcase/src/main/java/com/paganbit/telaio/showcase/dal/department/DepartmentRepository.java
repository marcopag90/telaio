package com.paganbit.telaio.showcase.dal.department;

import com.paganbit.telaio.jpa.JpaDalRepository;

import java.util.Optional;

/**
 * Repository of {@link Department}.
 */
public interface DepartmentRepository extends JpaDalRepository<Department, Long> {

    /**
     * Returns the department with the given name.
     *
     * @param name the name of the department
     * @return the department, or empty when none has the name
     */
    Optional<Department> findByName(String name);
}
