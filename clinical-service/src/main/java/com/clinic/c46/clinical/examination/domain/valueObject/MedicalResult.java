package com.clinic.c46.clinical.examination.domain.valueObject;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Builder
@Setter
@EqualsAndHashCode(of = "serviceId")
public class MedicalResult {
    private String doctorId;
    private String serviceId;
    private ResultStatus status;
}