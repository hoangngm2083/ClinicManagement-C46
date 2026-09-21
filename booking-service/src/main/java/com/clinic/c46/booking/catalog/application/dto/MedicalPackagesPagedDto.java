package com.clinic.c46.booking.catalog.application.dto;

import com.clinic.c46.platform.starter.web.BasePagedResponse;
import com.clinic.c46.booking.contract.dto.MedicalPackageDTO;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;


@Getter
@Setter
@NoArgsConstructor(force = true)
@SuperBuilder
public class MedicalPackagesPagedDto extends BasePagedResponse<MedicalPackageDTO> {
}
