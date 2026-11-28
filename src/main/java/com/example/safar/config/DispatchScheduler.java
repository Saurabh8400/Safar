package com.example.safar.config;

import com.example.safar.enums.TripStatus;
import com.example.safar.model.Booking;
import com.example.safar.repository.BookingRepository;
import com.example.safar.service.BookingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Runs every few seconds in the background. For every ride that is still SEARCHING it moves
 * the search forward: when the asked driver did not answer in time the next nearest driver is
 * asked, and when nobody is left the ride ends as NO_DRIVER.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DispatchScheduler {

    private final BookingRepository bookingRepository;
    private final BookingService bookingService;

    @Scheduled(fixedDelayString = "${safar.dispatch.tick-ms:3000}")
    public void tick() {
        for (Booking booking : bookingRepository.findByTripStatus(TripStatus.SEARCHING)) {
            try {
                bookingService.advanceSearch(booking.getBookingId());
            } catch (Exception e) {
                // One failing ride must not stop the others (e.g. a driver accepted at the same moment)
                log.warn("Dispatch step skipped for booking {}: {}", booking.getBookingId(), e.toString());
            }
        }
    }
}
