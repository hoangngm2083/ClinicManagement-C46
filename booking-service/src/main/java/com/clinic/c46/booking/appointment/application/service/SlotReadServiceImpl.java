package com.clinic.c46.booking.appointment.application.service;

import com.clinic.c46.booking.appointment.application.dto.SlotDto;
import com.clinic.c46.booking.appointment.application.port.in.SlotReadService;
import com.clinic.c46.booking.appointment.application.port.out.SlotViewRepository;
import com.clinic.c46.platform.starter.helper.PageAndSortHelper;
import com.clinic.c46.platform.starter.helper.SortDirection;
import com.clinic.c46.platform.starter.web.BasePagedResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.time.LocalDate;

@Service
@RequiredArgsConstructor
public class SlotReadServiceImpl implements SlotReadService {

    private final SlotViewRepository slotRepository;
    private final PageAndSortHelper pageAndSortHelper;

    @Override
    public BasePagedResponse<SlotDto> findByPackage(String medicalPackageId, LocalDate dateFrom, LocalDate dateTo) {
        LocalDate from = dateFrom != null ? dateFrom : LocalDate.now();
        LocalDate to = dateTo != null ? dateTo : LocalDate.now().plusWeeks(2);
        Pageable pageable = pageAndSortHelper.buildPageable(1, 50, "date", SortDirection.ASC);

        return pageAndSortHelper.toPaged(
                slotRepository.findAllByMedicalPackageIdAndDateBetween(medicalPackageId, from, to, pageable),
                slot -> SlotDto.builder()
                        .slotId(slot.getSlotId())
                        .medicalPackageId(medicalPackageId)
                        .shift(slot.getShift())
                        .maxQuantity(slot.getMaxQuantity())
                        .remainingQuantity(slot.getRemainingQuantity())
                        .date(slot.getDate())
                        .build(),
                BasePagedResponse::new);
    }
}
