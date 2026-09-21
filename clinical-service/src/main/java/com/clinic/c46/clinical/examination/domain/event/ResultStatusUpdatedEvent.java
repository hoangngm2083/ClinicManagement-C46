package com.clinic.c46.clinical.examination.domain.event;

import com.clinic.c46.clinical.examination.domain.valueObject.ResultStatus;
import lombok.Builder;

@Builder
public record ResultStatusUpdatedEvent(String examId, String serviceId, ResultStatus newStatus) {

}
