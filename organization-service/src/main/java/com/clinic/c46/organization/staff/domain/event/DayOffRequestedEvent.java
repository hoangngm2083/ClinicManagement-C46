package com.clinic.c46.organization.staff.domain.event;

import com.clinic.c46.organization.staff.domain.valueObject.DayOff;
import lombok.Builder;

import java.util.Set;


@Builder
public record DayOffRequestedEvent(String staffId, Set<DayOff> dayOffs) {
}
