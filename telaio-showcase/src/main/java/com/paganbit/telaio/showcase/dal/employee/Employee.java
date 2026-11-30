package com.paganbit.telaio.showcase.dal.employee;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonView;
import com.paganbit.telaio.showcase.dal.department.Department;
import jakarta.persistence.*;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * An employee, the entity of {@link EmployeeDalService}. Each field is visible to the roles of its
 * {@link EmployeeView}; a field without {@code @JsonView} is hidden from every role.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "employees")
@NamedEntityGraph(
    name = "Employee.withDepartment",
    attributeNodes = @NamedAttributeNode("department")
)
public class Employee {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    @JsonView(EmployeeView.User.class)
    private Long id;

    @NotBlank
    @Column(nullable = false)
    @JsonView(EmployeeView.User.class)
    @JsonProperty("employeeName")
    private String fullName;

    /**
     * The department, read-only and visible to every role; {@link #departmentId} re-points it.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "department_id", insertable = false, updatable = false)
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    @JsonView(EmployeeView.User.class)
    private Department department;

    /**
     * The identifier of the department, write-only; a write re-points the employee to that department.
     */
    @Column(name = "department_id")
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    @JsonView(EmployeeView.User.class)
    private Long departmentId;

    @NotBlank
    @Email
    @Column(nullable = false)
    @JsonView(EmployeeView.Admin.class)
    @JsonProperty("employeeEmail")
    private String email;

    @NotNull
    @Column(nullable = false, precision = 12, scale = 2)
    @JsonView(EmployeeView.Developer.class)
    private BigDecimal salary;

    @Column(columnDefinition = "TEXT")
    @JsonView(EmployeeView.Developer.class)
    private String performanceNotes;
}
