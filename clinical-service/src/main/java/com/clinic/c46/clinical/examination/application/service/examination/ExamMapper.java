package com.clinic.c46.clinical.examination.application.service.examination;

import com.clinic.c46.clinical.contract.dto.ExamDetailsDto;
import com.clinic.c46.clinical.contract.dto.MedicalResultDto;
import com.clinic.c46.clinical.examination.domain.valueObject.ResultStatus;
import com.clinic.c46.clinical.examination.infrastructure.adapter.persistence.jpa.projection.ExamView;
import com.clinic.c46.clinical.examination.infrastructure.adapter.persistence.jpa.projection.ResultView;
import com.clinic.c46.clinical.workflow.application.dto.ServiceForm;
import com.clinic.c46.clinical.workflow.application.port.in.ServiceCatalogLookup;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class ExamMapper {
    private final ServiceCatalogLookup serviceCatalog;

    public ExamDetailsDto toExamDetailsDto(ExamView examView) {
        // Collect all service IDs from results
        var serviceIds = examView.getResults().stream()
                .map(r -> r.getServiceId())
                .distinct()
                .toList();
        
        // Fetch all services in one query
        Map<String, ServiceForm> services = serviceCatalog.findForms(serviceIds);
        
        List<MedicalResultDto> resultDtos = examView.getResults().stream()
                .filter(r -> !r.getStatus().equals(ResultStatus.REMOVED))
                .map(r -> toMedicalResultViewDto(r, services.get(r.getServiceId())))
                .toList();

        return ExamDetailsDto.builder()
                .id(examView.getId())
                .patientId(examView.getPatientId())
                .patientName(examView.getPatientName())
                .patientEmail(examView.getPatientEmail())
                .medicalFormId(examView.getMedicalFormId())
                .results(resultDtos)
                .build();
    }

    private MedicalResultDto toMedicalResultViewDto(ResultView resultView, ServiceForm service) {
        return MedicalResultDto.builder()
                .doctorId(resultView.getDoctorId())
                .serviceId(resultView.getServiceId())
                .serviceName(service != null ? service.name() : null)
                .data(resultView.getData())
                .pdfUrl(resultView.getPdfUrl())
                .status(resultView.getStatus().name())
                .doctorName(resultView.getDoctorName())
                .serviceFormTemplate(service != null ? service.formTemplate() : null)
                .build();
    }
}

