package com.clinic.c46.booking.appointment.application.port.in;

import com.clinic.c46.booking.appointment.application.dto.SlotDto;
import com.clinic.c46.platform.starter.web.BasePagedResponse;

import java.time.LocalDate;

public interface SlotReadService {
    /** A missing bound defaults to today for {@code dateFrom} and two weeks ahead for {@code dateTo}. */
    BasePagedResponse<SlotDto> findByPackage(String medicalPackageId, LocalDate dateFrom, LocalDate dateTo);
}
