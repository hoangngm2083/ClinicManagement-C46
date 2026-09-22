package com.clinic.c46.booking.appointment.application.port.in;

import com.clinic.c46.booking.appointment.application.dto.AppointmentDetailsDto;
import com.clinic.c46.booking.appointment.application.dto.AppointmentDto;
import com.clinic.c46.booking.appointment.application.dto.AppointmentSearchCriteria;
import com.clinic.c46.platform.starter.web.BasePagedResponse;

import java.util.Optional;

public interface AppointmentReadService {
    BasePagedResponse<AppointmentDto> search(AppointmentSearchCriteria criteria);

    Optional<AppointmentDetailsDto> findById(String appointmentId);
}
