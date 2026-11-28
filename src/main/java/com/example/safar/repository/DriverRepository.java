package com.example.safar.repository;

import com.example.safar.enums.VehicleType;
import com.example.safar.model.Cab;
import com.example.safar.model.Driver;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface DriverRepository extends JpaRepository<Driver, Integer> {

    Optional<Driver> findByCab(Cab cab);

    // Drivers who are online and free with a vehicle of the given type
    @Query("select d from Driver d where d.cab.available = true and d.cab.vehicleType = :type")
    List<Driver> findOnlineByVehicleType(@Param("type") VehicleType type);
}
