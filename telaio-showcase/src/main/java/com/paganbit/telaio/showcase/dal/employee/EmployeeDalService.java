package com.paganbit.telaio.showcase.dal.employee;

import com.paganbit.telaio.core.annotation.DalService;
import com.paganbit.telaio.jpa.JpaDal;
import com.paganbit.telaio.security.adapter.PermitAllDalAuthAdapter;
import com.paganbit.telaio.security.annotation.DalSecurity;

/**
 * DAL of {@link Employee} with field-level RBAC through {@code @JsonView}.
 *
 * <p>{@link PermitAllDalAuthAdapter} allows every operation, and {@link EmployeeRbacAdapter} filters the
 * fields by the view of the principal.</p>
 */
@DalService(name = "employees")
@DalSecurity(
    authAdapterClass = PermitAllDalAuthAdapter.class,
    rbacAdapterClass = EmployeeRbacAdapter.class
)
public class EmployeeDalService extends JpaDal<Employee, Long> {
}
