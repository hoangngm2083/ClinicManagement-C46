package com.clinic.c46.booking.catalog.infrastructure.adapter.persistence.jpa.projection;


import com.clinic.c46.platform.starter.persistence.BaseView;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.*;

@Entity
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
@Table( name = "department_rep")
public class DepartmentViewRep extends BaseView {
    @Id
    private String id;
    private String name;
}
