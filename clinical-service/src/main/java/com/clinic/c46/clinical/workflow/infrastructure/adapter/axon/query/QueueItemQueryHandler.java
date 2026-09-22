package com.clinic.c46.clinical.workflow.infrastructure.adapter.axon.query;

import com.clinic.c46.clinical.workflow.application.dto.QueueItemDetailsDto;
import com.clinic.c46.clinical.workflow.application.dto.QueueItemDto;
import com.clinic.c46.clinical.workflow.application.dto.QueueItemResponse;
import com.clinic.c46.clinical.workflow.application.port.out.QueueItemViewRepository;
import com.clinic.c46.clinical.workflow.application.query.ExistProcessingItemQuery;
import com.clinic.c46.clinical.workflow.application.query.GetInProgressQueueItemByStaffIdQuery;
import com.clinic.c46.clinical.workflow.application.query.GetQueueItemByIdQuery;
import com.clinic.c46.clinical.workflow.application.query.GetQueueItemDetailsByIdQuery;
import com.clinic.c46.clinical.workflow.application.query.GetQueueItemResponseByIdQuery;
import com.clinic.c46.clinical.workflow.application.service.QueueItemMapper;
import com.clinic.c46.clinical.workflow.application.service.QueueItemResponseAssembler;
import com.clinic.c46.clinical.workflow.domain.aggregate.QueueItemStatus;
import com.clinic.c46.clinical.workflow.infrastructure.adapter.persistence.jpa.projection.QueueItemView;
import lombok.RequiredArgsConstructor;
import org.axonframework.queryhandling.QueryHandler;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;

@Component
@RequiredArgsConstructor
public class QueueItemQueryHandler {

    private final QueueItemViewRepository queueItemViewRepository;
    private final QueueItemMapper mapper;
    private final QueueItemResponseAssembler assembler;

    @QueryHandler
    public Optional<QueueItemDto> handle(GetQueueItemByIdQuery query) {
        return queueItemViewRepository.findById(query.queueItemId())
                .map(mapper::toDto);
    }

    @QueryHandler
    public Optional<QueueItemDetailsDto> handle(GetQueueItemDetailsByIdQuery query) {
        return queueItemViewRepository.findById(query.itemId())
                .map(mapper::toDetailsDto);
    }

    @QueryHandler
    public CompletableFuture<Optional<QueueItemResponse>> handle(GetQueueItemResponseByIdQuery query) {
        return assembleOptional(queueItemViewRepository.findById(query.queueItemId()));
    }

    @QueryHandler
    public boolean handle(ExistProcessingItemQuery query) {
        return queueItemViewRepository.existsByStaffIdAndStatus(query.staffId(), QueueItemStatus.IN_PROGRESS);
    }

    @QueryHandler
    public CompletableFuture<Optional<QueueItemResponse>> handle(GetInProgressQueueItemByStaffIdQuery query) {
        return assembleOptional(queueItemViewRepository.findByStaffIdAndStatus(query.staffId(),
                QueueItemStatus.IN_PROGRESS));
    }

    private CompletableFuture<Optional<QueueItemResponse>> assembleOptional(Optional<QueueItemView> view) {
        return view.map(item -> assembler.assemble(item.getId(), item.getMedicalFormId(), item.getType(),
                        item.getServiceId()).thenApply(Optional::of))
                .orElseGet(() -> CompletableFuture.completedFuture(Optional.empty()));
    }
}
