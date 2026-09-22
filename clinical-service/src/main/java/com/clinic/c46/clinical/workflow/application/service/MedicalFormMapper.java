package com.clinic.c46.clinical.workflow.application.service;

import com.clinic.c46.clinical.contract.dto.MedicalFormDto;
import com.clinic.c46.clinical.workflow.infrastructure.adapter.persistence.jpa.projection.MedicalFormView;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface MedicalFormMapper {

    MedicalFormDto toDto(MedicalFormView view);
}
