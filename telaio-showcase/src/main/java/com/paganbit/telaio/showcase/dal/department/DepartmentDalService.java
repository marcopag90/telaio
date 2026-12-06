package com.paganbit.telaio.showcase.dal.department;

import com.paganbit.telaio.core.annotation.DalService;
import com.paganbit.telaio.jpa.JpaDal;

/**
 * DAL of {@link Department}.
 *
 * <p>A department is edited through this DAL only, never through the employees that reference it.</p>
 *
 * <p>Without {@code @DalSecurity}, every operation is allowed.</p>
 */
@DalService(name = "departments")
public class DepartmentDalService extends JpaDal<Department, Long> {
}
