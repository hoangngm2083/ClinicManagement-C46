package com.clinic.c46.clinical.workflow.infrastructure.adapter.persistence.jpa.projection;

import com.clinic.c46.platform.starter.persistence.JsonNodeConverter;
import com.clinic.c46.platform.starter.persistence.BaseView;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.persistence.*;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.CacheConcurrencyStrategy;

@Entity
@Table(name = "medical_service_rep")
@EqualsAndHashCode(callSuper = false, of = "id")
@NoArgsConstructor
@Setter
@Getter
@SuperBuilder
@Cacheable
@org.hibernate.annotations.Cache(usage = CacheConcurrencyStrategy.READ_WRITE)
public class ServiceRepView extends BaseView {
    @Id
    private String id;
    private String name;
    private int processingPriority;
    private String departmentId;
    @jakarta.persistence.Column(columnDefinition = "TEXT")
    @Convert(converter = JsonNodeConverter.class)
    private JsonNode formTemplate;
}
