package com.clinic.c46.booking.appointment.infrastructure.adapter.in.web.dto;

import com.clinic.c46.booking.appointment.application.dto.AppointmentDto;
import com.clinic.c46.platform.starter.web.BasePagedResponse;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

@Getter
@Setter
@NoArgsConstructor(force = true)
@SuperBuilder
public class AppointmentsPagedResponse extends BasePagedResponse<AppointmentDto> {
}
