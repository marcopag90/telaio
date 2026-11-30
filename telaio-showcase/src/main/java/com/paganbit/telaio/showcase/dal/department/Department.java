package com.paganbit.telaio.showcase.dal.department;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonView;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * A department, the entity of {@link DepartmentDalService}, referenced by {@code Employee}.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "departments")
public class Department {

    /**
     * The view of the department fields, visible in every view that extends it.
     */
    public interface PublicView {
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    @JsonView(PublicView.class)
    private Long id;

    @NotBlank
    @Column(nullable = false, unique = true)
    @JsonView(PublicView.class)
    private String name;
}
