package com.clinic.c46.clinical.workflow.infrastructure.adapter.helper;


import com.clinic.c46.clinical.contract.dto.MedicalFormDto;
import com.clinic.c46.clinical.workflow.application.service.medicalForm.dto.CreateMedicalFormDto;
import com.clinic.c46.clinical.workflow.infrastructure.adapter.controller.dto.CreateMedicalFormRequest;
import com.clinic.c46.clinical.workflow.infrastructure.adapter.persistence.projection.MedicalFormView;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface MedicalFormMapper {

    CreateMedicalFormDto toDto(CreateMedicalFormRequest request);

    MedicalFormDto toDto(MedicalFormView view);
}
