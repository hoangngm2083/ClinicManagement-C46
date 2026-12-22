package com.clinic.c46.clinical.workflow.infrastructure.adapter.axon.query;

import com.clinic.c46.clinical.workflow.application.dto.PackageRepDto;
import com.clinic.c46.clinical.workflow.application.port.out.PackageRepViewRepository;
import com.clinic.c46.clinical.workflow.application.query.ExistsAllPackageByIdsQuery;
import com.clinic.c46.clinical.workflow.application.query.GetAllPackageByIdsQuery;
import com.clinic.c46.clinical.workflow.application.service.PackageViewReader;
import lombok.RequiredArgsConstructor;
import org.axonframework.queryhandling.QueryHandler;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class PackageQueryHandler {

    private final PackageRepViewRepository packageRepViewRepository;
    private final PackageViewReader packageViewReader;

    @QueryHandler
    public boolean handle(ExistsAllPackageByIdsQuery query) {
        if (query.packageIds().isEmpty()) {
            return false;
        }
        return packageRepViewRepository.countByIdInAndDeletedAtIsNull(query.packageIds()) == query.packageIds().size();
    }

    @QueryHandler
    public List<PackageRepDto> handle(GetAllPackageByIdsQuery query) {
        return packageViewReader.findActiveByIds(query.packageIds());
    }
}
