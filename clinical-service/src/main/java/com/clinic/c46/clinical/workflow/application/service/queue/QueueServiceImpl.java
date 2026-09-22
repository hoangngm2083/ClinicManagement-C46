package com.clinic.c46.clinical.workflow.application.service.queue;

import com.clinic.c46.clinical.workflow.application.port.in.QueueService;
import com.clinic.c46.platform.starter.exception.ResourceNotFoundException;
import com.clinic.c46.clinical.workflow.application.port.out.StaffDirectory;
import com.clinic.c46.clinical.workflow.application.dto.QueueItemDto;
import com.clinic.c46.clinical.workflow.application.dto.QueueItemResponse;
import com.clinic.c46.clinical.workflow.application.query.*;
import com.clinic.c46.clinical.workflow.application.port.out.WebSocketNotifier;
import com.clinic.c46.clinical.workflow.domain.command.ApproveAdditionalServicesCommand;
import com.clinic.c46.clinical.workflow.domain.command.TakeNextItemCommand;
import lombok.RequiredArgsConstructor;
import org.axonframework.commandhandling.CommandExecutionException;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.messaging.responsetypes.ResponseTypes;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

@Service
@RequiredArgsConstructor
public class QueueServiceImpl implements QueueService {

    private final CommandGateway commandGateway;
    private final QueryGateway queryGateway;
    private final WebSocketNotifier webSocketNotifier;
    private final StaffDirectory staffDirectory;

    @Override
    public void requestGetQueueItem(String doctorId, String queueId) {

        if (isStaffExisted(doctorId)) {
            handleException(doctorId, new ResourceNotFoundException("Mã nhân viên"));
            return;
        }

        Boolean isStaffInProcess = queryGateway.query(new ExistProcessingItemQuery(doctorId), Boolean.class)
                .join();

        if (Boolean.TRUE.equals(isStaffInProcess)) {
            handleException(doctorId, new IllegalStateException("Bạn đang có một hồ sơ khác cần xử lý!"));
            return;
        }

        Optional<String> itemId = queryGateway.query(new GetItemIdOfTopQueueQuery(queueId),
                ResponseTypes.optionalInstanceOf(String.class))
                .join();

        if (itemId.isEmpty()) {
            handleException(doctorId, new ResourceNotFoundException("Bệnh nhân đang chờ"));
            return;
        }

        commandGateway.send(new TakeNextItemCommand(itemId.get(), doctorId))
                .whenComplete((result, throwable) -> {
                    if (throwable != null) {
                        handleException(doctorId, throwable);
                    }
                });
    }

    @Override
    public CompletableFuture<Void> requestAdditionalServices(String doctorId, String queueItemId,
            Set<String> additionalServiceIds) {
        if (isStaffExisted(doctorId)) {
            throw new ResourceNotFoundException("Mã nhân viên");
        }

        Boolean isPackageExisted = queryGateway.query(new ExistsAllPackageByIdsQuery(additionalServiceIds),
                ResponseTypes.instanceOf(Boolean.class))
                .join();

        if (Boolean.FALSE.equals(isPackageExisted)) {
            throw new ResourceNotFoundException("Các dịch vụ yêu cầu bổ sung");
        }

        Optional<QueueItemDto> queueItemDto = queryGateway.query(new GetQueueItemByIdQuery(queueItemId),
                ResponseTypes.optionalInstanceOf(QueueItemDto.class))
                .join();

        if (queueItemDto.isEmpty()) {
            throw new ResourceNotFoundException("Hồ sơ khám");
        }

        QueueItemDto queueItem = queueItemDto.get();

        ApproveAdditionalServicesCommand command = ApproveAdditionalServicesCommand.builder()
                .medicalFormId(queueItem.medicalFormId())
                .additionalServiceIds(additionalServiceIds)
                .build();

        return commandGateway.send(command);
    }

    @Override
    public CompletableFuture<Optional<QueueItemResponse>> getInProgressItem(String staffId) {
        return queryGateway.query(new GetInProgressQueueItemByStaffIdQuery(staffId),
                ResponseTypes.optionalInstanceOf(QueueItemResponse.class));

    }

    /** Inverted on purpose: every caller asks "is this staff id unknown?" before refusing the request. */
    private boolean isStaffExisted(String staffId) {
        return !staffDirectory.exists(staffId);
    }

    private void handleException(String staffId, Throwable throwable) {

        if (throwable != null) {
            Throwable actual = throwable;

            // Bóc CompletionException
            if (actual instanceof CompletionException && actual.getCause() != null) {
                actual = actual.getCause();
            }
            // Bóc CommandExecutionException
            if (actual instanceof CommandExecutionException && actual.getCause() != null) {
                actual = actual.getCause();
            }
            webSocketNotifier.notifyErrorToUser(staffId, actual.getMessage());
        }

    }

}
