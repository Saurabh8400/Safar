package com.example.safar.controller;

import com.example.safar.config.AuthInterceptor;
import com.example.safar.dto.request.RideBookRequest;
import com.example.safar.dto.request.StartRideRequest;
import com.example.safar.dto.response.BookingResponse;
import com.example.safar.model.UserAccount;
import com.example.safar.service.BookingService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/booking")
@RequiredArgsConstructor
public class BookingController {

    private final BookingService bookingService;

    // ---- rider ----

    // The rider is the logged-in user, never an ID sent by the client
    @PostMapping("/request")
    @ResponseStatus(HttpStatus.CREATED)
    public BookingResponse requestRide(@Valid @RequestBody RideBookRequest request,
                                       @RequestAttribute(AuthInterceptor.ACCOUNT_ATTRIBUTE) UserAccount account) {
        return bookingService.requestRide(request, account);
    }

    // ---- driver ----

    @GetMapping("/offers")
    public List<BookingResponse> offers(@RequestAttribute(AuthInterceptor.ACCOUNT_ATTRIBUTE) UserAccount account) {
        return bookingService.getOffers(account);
    }

    @PutMapping("/{bookingId}/accept")
    public BookingResponse accept(@PathVariable int bookingId,
                                  @RequestAttribute(AuthInterceptor.ACCOUNT_ATTRIBUTE) UserAccount account) {
        return bookingService.acceptOffer(bookingId, account);
    }

    @PutMapping("/{bookingId}/decline")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void decline(@PathVariable int bookingId,
                        @RequestAttribute(AuthInterceptor.ACCOUNT_ATTRIBUTE) UserAccount account) {
        bookingService.declineOffer(bookingId, account);
    }

    @PutMapping("/{bookingId}/start")
    public BookingResponse start(@PathVariable int bookingId,
                                 @Valid @RequestBody StartRideRequest request,
                                 @RequestAttribute(AuthInterceptor.ACCOUNT_ATTRIBUTE) UserAccount account) {
        return bookingService.startRide(bookingId, request.getPin(), account);
    }

    @PutMapping("/{bookingId}/complete")
    public BookingResponse complete(@PathVariable int bookingId,
                                    @RequestAttribute(AuthInterceptor.ACCOUNT_ATTRIBUTE) UserAccount account) {
        return bookingService.completeRide(bookingId, account);
    }

    // ---- both ----

    @GetMapping("/my")
    public List<BookingResponse> myBookings(
            @RequestAttribute(AuthInterceptor.ACCOUNT_ATTRIBUTE) UserAccount account) {
        return bookingService.getMyBookings(account);
    }

    @GetMapping("/{bookingId}")
    public BookingResponse getBooking(@PathVariable int bookingId,
                                      @RequestAttribute(AuthInterceptor.ACCOUNT_ATTRIBUTE) UserAccount account) {
        return bookingService.getBooking(bookingId, account);
    }

    // Rider: cancel the ride. Driver: "cannot make it" before the ride starts.
    @PutMapping("/{bookingId}/cancel")
    public BookingResponse cancel(@PathVariable int bookingId,
                                  @RequestAttribute(AuthInterceptor.ACCOUNT_ATTRIBUTE) UserAccount account) {
        return bookingService.cancelRide(bookingId, account);
    }
}
