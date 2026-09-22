package com.clinic.c46.booking.appointment.infrastructure.adapter.persistence.jpa.projector;


import org.axonframework.config.ProcessingGroup;
import com.clinic.c46.booking.appointment.application.port.out.SlotViewRepository;
import com.clinic.c46.booking.appointment.domain.event.LockedSlotReleasedEvent;
import com.clinic.c46.booking.appointment.domain.event.SlotCreatedEvent;
import com.clinic.c46.booking.appointment.domain.event.SlotLockedEvent;
import com.clinic.c46.booking.appointment.domain.event.SlotMaxQuantityUpdatedEvent;
import com.clinic.c46.booking.appointment.infrastructure.adapter.persistence.jpa.projection.SlotView;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.axonframework.eventhandling.EventHandler;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
@ProcessingGroup("com.clinic.c46.booking.appointment.application.listener")
public class SlotProjection {

    private final SlotViewRepository slotRepository;


    @EventHandler
    public void on(SlotCreatedEvent event) {
        SlotView slotView = new SlotView(event.slotId(), event.medicalPackageId(), event.shift(), event.maxQuantity(),
                event.date());

        log.info("===========   Slot Projection: slot {} created    ===========", slotView.getSlotId());
        slotRepository.save(slotView);
    }

    @EventHandler
    public void on(SlotLockedEvent event) {


        SlotView slotView = slotRepository.findById(event.slotId())
                .orElseThrow(() -> new IllegalStateException("Slot not found: " + event.slotId()));

        slotView.lock();

        log.info("===========   Slot Projection: slot {} locked    ===========", slotView.getSlotId());
        slotRepository.save(slotView);
    }

    /** Booking cancelled/timed out -> give the seat back. Must be {@code release()}, not {@code lock()}. */
    @EventHandler
    public void on(LockedSlotReleasedEvent event) {
        SlotView slotView = slotRepository.findById(event.slotId())
                .orElseThrow(() -> new IllegalStateException("Slot not found: " + event.slotId()));

        slotView.release();

        log.info("===========   Slot Projection: slot {} released ===========", slotView.getSlotId());
        slotRepository.save(slotView);
    }

    @EventHandler
    public void on(SlotMaxQuantityUpdatedEvent event) {
        SlotView slotView = slotRepository.findById(event.slotId())
                .orElseThrow(() -> new IllegalStateException("Slot not found: " + event.slotId()));

        // Update max quantity and adjust remaining quantity
        int difference = event.newMaxQuantity() - event.oldMaxQuantity();
        slotView.updateMaxQuantity(event.newMaxQuantity(), difference);

        log.info("===========   Slot Projection: slot {} max quantity updated from {} to {} ===========",
                slotView.getSlotId(), event.oldMaxQuantity(), event.newMaxQuantity());
        slotRepository.save(slotView);
    }


}
