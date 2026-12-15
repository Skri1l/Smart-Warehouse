package com.skr1l.backend.device.repository;

import com.skr1l.backend.device.Device;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface DeviceRepository extends JpaRepository<Device, Long> {

    boolean existsByDeviceKey(String deviceKey);

    boolean existsByShelfId(Long shelfId);

    boolean existsByDeviceKeyAndIdNot(String deviceKey, Long id);

    boolean existsByShelfIdAndIdNot(Long shelfId, Long id);

    @Query(value = "SELECT EXISTS (SELECT 1 FROM devices WHERE device_key = :deviceKey)", nativeQuery = true)
    boolean existsByDeviceKeyInAnyCompany(@Param("deviceKey") String deviceKey);

    @Query(value = "SELECT EXISTS (SELECT 1 FROM devices WHERE device_key = :deviceKey AND id <> :id)",
            nativeQuery = true)
    boolean existsByDeviceKeyInAnyCompanyAndIdNot(@Param("deviceKey") String deviceKey, @Param("id") Long id);
}