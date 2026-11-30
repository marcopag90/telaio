package com.paganbit.telaio.showcase.dal.employee;

import com.paganbit.telaio.showcase.dal.department.Department;

/**
 * The {@code @JsonView} hierarchy of {@link Employee}: each view shows the fields of the views it extends.
 */
public interface EmployeeView {

    /**
     * The fields visible to every role. It extends {@link Department.PublicView}, so a nested department
     * shows its fields.
     */
    interface User extends Department.PublicView {
    }

    /**
     * The fields visible to {@code ADMIN} and {@code DEVELOPER}.
     */
    interface Admin extends User {
    }

    /**
     * The fields visible to {@code DEVELOPER} only.
     */
    interface Developer extends Admin {
    }
}
