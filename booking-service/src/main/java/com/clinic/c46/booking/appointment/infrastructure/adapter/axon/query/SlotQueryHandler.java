package com.clinic.c46.booking.appointment.infrastructure.adapter.axon.query;


import com.clinic.c46.booking.appointment.application.port.out.SlotViewRepository;
import com.clinic.c46.booking.appointment.domain.query.ExistsBySlotIdQuery;
import com.clinic.c46.booking.appointment.domain.query.ExistsSlotByDateShiftPackageQuery;
import com.clinic.c46.booking.appointment.domain.query.FindSlotByIdQuery;
import com.clinic.c46.booking.appointment.infrastructure.adapter.persistence.jpa.projection.SlotView;
import com.clinic.c46.platform.starter.query.BaseQueryHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.axonframework.queryhandling.QueryHandler;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class SlotQueryHandler extends BaseQueryHandler {

    private final SlotViewRepository slotRepository;



    @QueryHandler
    public SlotView handle(FindSlotByIdQuery query) {
        return slotRepository.findById(query.slotId())
                .orElse(null);

    }

    @QueryHandler
    public Boolean handle(ExistsBySlotIdQuery query) {
        return slotRepository.existsById(query.slotId());
    }

    @QueryHandler
    public Boolean handle(ExistsSlotByDateShiftPackageQuery query) {
        return slotRepository.existsByDateAndShiftAndMedicalPackageId(query.date(), query.shift(), query.medicalPackageId());
    }


}
