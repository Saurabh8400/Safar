package com.example.safar.repository;

import com.example.safar.enums.TripStatus;
import com.example.safar.model.Booking;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface BookingRepository extends JpaRepository<Booking, Integer> {

    List<Booking> findByCustomer_CustomerIdOrderByBookedAtDesc(int customerId);

    List<Booking> findByDriver_DriverIdOrderByBookedAtDesc(int driverId);

    boolean existsByCustomer_CustomerIdAndTripStatusIn(int customerId, Collection<TripStatus> statuses);

    boolean existsByDriver_DriverIdAndTripStatusIn(int driverId, Collection<TripStatus> statuses);

    List<Booking> findByTripStatus(TripStatus tripStatus);

    List<Booking> findByOfferedDriver_DriverIdAndTripStatus(int driverId, TripStatus tripStatus);
}
