package com.clinic.c46.clinical.workflow.application.port.out;

import com.clinic.c46.clinical.workflow.infrastructure.adapter.persistence.jpa.projection.PackageRepView;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Set;

@Repository
public interface PackageRepViewRepository extends JpaRepository<PackageRepView, String>, JpaSpecificationExecutor<PackageRepView> {
    long countByIdInAndDeletedAtIsNull(Set<String> ids);

    boolean existsByServicesId(String serviceId);

    @Query("SELECT p.id FROM PackageRepView p WHERE p.id IN :ids")
    Set<String> findIdByPackageIdIn(@Param("ids") Set<String> ids);


}
