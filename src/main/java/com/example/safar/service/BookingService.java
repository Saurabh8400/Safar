package com.example.safar.service;

import com.example.safar.dto.request.RideBookRequest;
import com.example.safar.dto.response.BookingResponse;
import com.example.safar.enums.Role;
import com.example.safar.enums.TripStatus;
import com.example.safar.enums.VehicleType;
import com.example.safar.exception.*;
import com.example.safar.model.*;
import com.example.safar.repository.BookingRepository;
import com.example.safar.repository.CabRepository;
import com.example.safar.repository.CustomerRepository;
import com.example.safar.repository.DriverRepository;
import com.example.safar.transformer.BookingTransformer;
import com.example.safar.util.GeoUtil;
import com.example.safar.util.RoleGuard;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The whole ride life:
 * rider requests -> nearest driver is asked -> driver accepts -> driver goes to pickup
 * -> rider shares the PIN -> driver starts the ride -> driver finishes the ride.
 */
@Service
@RequiredArgsConstructor
public class BookingService {

    private static final int MAX_PIN_ATTEMPTS = 5;

    private final CustomerRepository customerRepository;
    private final DriverRepository driverRepository;
    private final CabRepository cabRepository;
    private final BookingRepository bookingRepository;
    private final RouteService routeService;
    private final DispatchService dispatchService;

    private final SecureRandom random = new SecureRandom();

    // How long one driver has to answer a request
    @Value("${safar.dispatch.offer-seconds:30}")
    private int offerSeconds;

    // After this long without any driver accepting, the search ends
    @Value("${safar.dispatch.search-timeout-seconds:90}")
    private int searchTimeoutSeconds;

    /* ===================== rider ===================== */

    @Transactional
    public BookingResponse requestRide(RideBookRequest request, UserAccount account) {
        RoleGuard.require(account, Role.RIDER);
        int customerId = account.getCustomer().getCustomerId();

        if (bookingRepository.existsByCustomer_CustomerIdAndTripStatusIn(customerId, TripStatus.ACTIVE)) {
            throw new BadRequestException("You already have an active ride. Finish or cancel it first.");
        }

        Customer customer = customerRepository.findById(customerId)
                .orElseThrow(() -> new CustomerNotFoundException("Invalid customer ID"));

        RouteService.Route route = routeService.resolve(
                request.getPickup(), request.getPickupLat(), request.getPickupLng(), request.getDestination());
        VehicleType type = request.getVehicleType();
        LocalDateTime now = LocalDateTime.now();

        Booking booking = Booking.builder()
                .vehicleType(type)
                .pickup(route.pickupLabel())
                .pickupLat(route.pickupLat())
                .pickupLng(route.pickupLng())
                .destination(route.destinationLabel())
                .destLat(route.destLat())
                .destLng(route.destLng())
                .tripDistanceKm(GeoUtil.round1(route.distanceKm()))
                .billAmount(type.fareFor(route.distanceKm()))
                .tripStatus(TripStatus.SEARCHING)
                .startPin(String.valueOf(1000 + random.nextInt(9000)))
                .searchStartedAt(now)
                .customer(customer)
                .build();

        offerToNextDriver(booking, now);   // ask the nearest driver straight away

        Booking saved = bookingRepository.saveAndFlush(booking);
        return BookingTransformer.toResponse(saved, Role.RIDER);
    }

    // Rider: cancel while searching or before the ride starts. Driver: cannot-make-it before the ride starts.
    @Transactional
    public BookingResponse cancelRide(int bookingId, UserAccount account) {
        Booking booking = findBooking(bookingId);
        LocalDateTime now = LocalDateTime.now();

        if (account.getRole() == Role.RIDER) {
            assertRider(booking, account);
            if (booking.getTripStatus() == TripStatus.SEARCHING) {
                clearOffer(booking);
            } else if (booking.getTripStatus() == TripStatus.ACCEPTED) {
                freeDriver(booking.getDriver());
            } else {
                throw new BadRequestException("A ride that has started can only be finished by the driver");
            }
            booking.setTripStatus(TripStatus.CANCELLED);
        } else {
            assertAssignedDriver(booking, account);
            if (booking.getTripStatus() != TripStatus.ACCEPTED) {
                throw new BadRequestException("You can only cancel before the ride starts");
            }
            // The ride goes back to searching and the next nearest driver is asked
            Driver leaving = booking.getDriver();
            addTried(booking, leaving.getDriverId());
            freeDriver(leaving);
            booking.setDriver(null);
            booking.setAcceptedAt(null);
            booking.setPinAttempts(0);
            booking.setTripStatus(TripStatus.SEARCHING);
            booking.setSearchStartedAt(now);
            offerToNextDriver(booking, now);
        }

        Booking saved = bookingRepository.saveAndFlush(booking);
        return BookingTransformer.toResponse(saved, account.getRole());
    }

    /* ===================== driver ===================== */

    // Ride requests waiting for this driver's answer
    @Transactional(readOnly = true)
    public List<BookingResponse> getOffers(UserAccount account) {
        RoleGuard.require(account, Role.DRIVER);
        LocalDateTime now = LocalDateTime.now();
        return bookingRepository
                .findByOfferedDriver_DriverIdAndTripStatus(account.getDriver().getDriverId(), TripStatus.SEARCHING)
                .stream()
                .filter(b -> b.getOfferExpiresAt() != null && b.getOfferExpiresAt().isAfter(now))
                .map(b -> BookingTransformer.toResponse(b, Role.DRIVER))
                .toList();
    }

    @Transactional
    public BookingResponse acceptOffer(int bookingId, UserAccount account) {
        RoleGuard.require(account, Role.DRIVER);
        Booking booking = findBooking(bookingId);
        assertOfferedTo(booking, account);

        LocalDateTime now = LocalDateTime.now();
        if (booking.getOfferExpiresAt() == null || !booking.getOfferExpiresAt().isAfter(now)) {
            throw new BadRequestException("This request has expired");
        }

        Driver driver = driverRepository.findById(account.getDriver().getDriverId())
                .orElseThrow(() -> new DriverNotFoundException("Invalid driver ID"));
        Cab cab = driver.getCab();
        if (cab == null || !cab.isAvailable()) {
            throw new BadRequestException("You need to be online and free to accept a ride");
        }

        // The driver is now busy. saveAndFlush runs the @Version check immediately.
        cab.setAvailable(false);
        cabRepository.saveAndFlush(cab);

        booking.setDriver(driver);
        booking.setOfferedDriver(null);
        booking.setOfferExpiresAt(null);
        booking.setAcceptedAt(now);
        booking.setTripStatus(TripStatus.ACCEPTED);

        Booking saved = bookingRepository.saveAndFlush(booking);
        return BookingTransformer.toResponse(saved, Role.DRIVER);
    }

    @Transactional
    public void declineOffer(int bookingId, UserAccount account) {
        RoleGuard.require(account, Role.DRIVER);
        Booking booking = findBooking(bookingId);
        assertOfferedTo(booking, account);

        addTried(booking, account.getDriver().getDriverId());
        clearOffer(booking);
        offerToNextDriver(booking, LocalDateTime.now());   // pass it to the next nearest driver
        bookingRepository.saveAndFlush(booking);
    }

    // The driver enters the PIN the rider shared. A wrong PIN is counted even though an error is returned
    // (noRollbackFor keeps the counter).
    @Transactional(noRollbackFor = BadRequestException.class)
    public BookingResponse startRide(int bookingId, String pin, UserAccount account) {
        RoleGuard.require(account, Role.DRIVER);
        Booking booking = findBooking(bookingId);
        assertAssignedDriver(booking, account);

        if (booking.getTripStatus() != TripStatus.ACCEPTED) {
            throw new BadRequestException("This ride cannot be started (it is " + booking.getTripStatus() + ")");
        }
        if (booking.getPinAttempts() >= MAX_PIN_ATTEMPTS) {
            throw new BadRequestException("Too many wrong PINs. Ask the rider to cancel and book again.");
        }
        if (!booking.getStartPin().equals(pin)) {
            booking.setPinAttempts(booking.getPinAttempts() + 1);
            bookingRepository.saveAndFlush(booking);
            int left = MAX_PIN_ATTEMPTS - booking.getPinAttempts();
            throw new BadRequestException("Wrong PIN. " + left + (left == 1 ? " attempt" : " attempts") + " left.");
        }

        booking.setTripStatus(TripStatus.IN_PROGRESS);
        booking.setStartedAt(LocalDateTime.now());
        Booking saved = bookingRepository.saveAndFlush(booking);
        return BookingTransformer.toResponse(saved, Role.DRIVER);
    }

    // Only the driver finishes a ride. The driver is then free again, positioned at the destination.
    @Transactional
    public BookingResponse completeRide(int bookingId, UserAccount account) {
        RoleGuard.require(account, Role.DRIVER);
        Booking booking = findBooking(bookingId);
        assertAssignedDriver(booking, account);

        if (booking.getTripStatus() != TripStatus.IN_PROGRESS) {
            throw new BadRequestException("Start the ride with the rider's PIN before finishing it");
        }

        LocalDateTime now = LocalDateTime.now();
        booking.setTripStatus(TripStatus.COMPLETED);
        booking.setCompletedAt(now);

        Cab cab = booking.getDriver().getCab();
        cab.setAvailable(true);
        cab.setLatitude(booking.getDestLat());
        cab.setLongitude(booking.getDestLng());
        cab.setLocationLabel(booking.getDestination());
        cab.setLocationUpdatedAt(now);
        cabRepository.saveAndFlush(cab);

        Booking saved = bookingRepository.saveAndFlush(booking);
        return BookingTransformer.toResponse(saved, Role.DRIVER);
    }

    /* ===================== both ===================== */

    @Transactional(readOnly = true)
    public List<BookingResponse> getMyBookings(UserAccount account) {
        List<Booking> bookings = account.getRole() == Role.RIDER
                ? bookingRepository.findByCustomer_CustomerIdOrderByBookedAtDesc(account.getCustomer().getCustomerId())
                : bookingRepository.findByDriver_DriverIdOrderByBookedAtDesc(account.getDriver().getDriverId());
        return bookings.stream().map(b -> BookingTransformer.toResponse(b, account.getRole())).toList();
    }

    @Transactional(readOnly = true)
    public BookingResponse getBooking(int bookingId, UserAccount account) {
        Booking booking = findBooking(bookingId);
        if (account.getRole() == Role.RIDER) {
            assertRider(booking, account);
        } else {
            assertAssignedDriver(booking, account);
        }
        return BookingTransformer.toResponse(booking, account.getRole());
    }

    /* ===================== dispatch (also called by the scheduler) ===================== */

    // One step of the search: if the current driver did not answer in time, ask the next nearest one;
    // if nobody is left and the search time is over, mark the ride NO_DRIVER.
    @Transactional
    public void advanceSearch(int bookingId) {
        Booking booking = bookingRepository.findById(bookingId).orElse(null);
        if (booking == null || booking.getTripStatus() != TripStatus.SEARCHING) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();

        if (booking.getOfferedDriver() != null) {
            if (booking.getOfferExpiresAt() != null && booking.getOfferExpiresAt().isAfter(now)) {
                return;   // the driver is still deciding
            }
            addTried(booking, booking.getOfferedDriver().getDriverId());   // no answer in time
            clearOffer(booking);
        }
        offerToNextDriver(booking, now);
        bookingRepository.save(booking);
    }

    private void offerToNextDriver(Booking booking, LocalDateTime now) {
        List<DispatchService.Candidate> candidates = dispatchService.findCandidates(
                booking.getVehicleType(), booking.getPickupLat(), booking.getPickupLng(),
                parseIds(booking.getTriedDriverIds()));

        if (!candidates.isEmpty()) {
            booking.setOfferedDriver(candidates.get(0).driver());      // nearest first
            booking.setOfferExpiresAt(now.plusSeconds(offerSeconds));
            return;
        }

        clearOffer(booking);
        LocalDateTime started = booking.getSearchStartedAt() != null ? booking.getSearchStartedAt() : now;
        if (started.plusSeconds(searchTimeoutSeconds).isBefore(now)) {
            booking.setTripStatus(TripStatus.NO_DRIVER);
        }
    }

    /* ===================== helpers ===================== */

    private void clearOffer(Booking booking) {
        booking.setOfferedDriver(null);
        booking.setOfferExpiresAt(null);
    }

    private void freeDriver(Driver driver) {
        Cab cab = driver.getCab();
        cab.setAvailable(true);
        cabRepository.saveAndFlush(cab);
    }

    private Set<Integer> parseIds(String csv) {
        Set<Integer> ids = new HashSet<>();
        if (csv != null && !csv.isBlank()) {
            for (String part : csv.split(",")) {
                ids.add(Integer.parseInt(part.trim()));
            }
        }
        return ids;
    }

    private void addTried(Booking booking, int driverId) {
        Set<Integer> ids = parseIds(booking.getTriedDriverIds());
        ids.add(driverId);
        booking.setTriedDriverIds(ids.stream().map(String::valueOf).collect(Collectors.joining(",")));
    }

    private void assertRider(Booking booking, UserAccount account) {
        if (booking.getCustomer().getCustomerId() != account.getCustomer().getCustomerId()) {
            throw new ForbiddenException("This ride does not belong to you");
        }
    }

    private void assertAssignedDriver(Booking booking, UserAccount account) {
        if (booking.getDriver() == null
                || booking.getDriver().getDriverId() != account.getDriver().getDriverId()) {
            throw new ForbiddenException("This ride is not assigned to you");
        }
    }

    private void assertOfferedTo(Booking booking, UserAccount account) {
        boolean offeredToMe = booking.getTripStatus() == TripStatus.SEARCHING
                && booking.getOfferedDriver() != null
                && booking.getOfferedDriver().getDriverId() == account.getDriver().getDriverId();
        if (!offeredToMe) {
            throw new BadRequestException("This ride request is no longer available");
        }
    }

    private Booking findBooking(int bookingId) {
        return bookingRepository.findById(bookingId)
                .orElseThrow(() -> new BookingNotFoundException("Invalid booking ID"));
    }
}
