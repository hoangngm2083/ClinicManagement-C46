package com.clinic.c46.BookingService.domain.view;

import com.clinic.c46.CommonService.domain.BaseView;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Table(name = "slot")
public class SlotView extends BaseView {
    @Id
    private String slotId;
    private String medicalPackageId;
    private LocalDate date;
    private int shift;
    private int maxQuantity;
    private int remainingQuantity;

    public SlotView(String slotId, String medicalPackageId, int shift, int maxQuantity,LocalDate date) {
        this.slotId = slotId;
        this.medicalPackageId = medicalPackageId;
        this.shift = shift;
        this.maxQuantity = maxQuantity;
        this.remainingQuantity = this.maxQuantity;
        this.date = date;
        this.setCreatedAt(LocalDateTime.now());
        this.setUpdatedAt(LocalDateTime.now());
    }


    /**
     * Clamps instead of throwing: this is a read model, the real invariant lives in
     * {@code SlotAggregate}. Throwing inside an {@code @EventHandler} makes the processor retry
     * forever and freezes every projection in the group. Clamping is also replay-safe.
     */
    public void lock() {
        if (this.remainingQuantity <= 0) {
            return;
        }
        this.remainingQuantity--;
    }

    /** Returns a held seat (cancel/timeout/compensation). Clamps at max, same reason as {@link #lock()}. */
    public void release() {
        if (this.remainingQuantity >= this.maxQuantity) {
            return;
        }
        this.remainingQuantity++;
    }

    public void updateMaxQuantity(int newMaxQuantity, int difference) {
        this.maxQuantity = newMaxQuantity;
        this.remainingQuantity += difference;
    }
}
