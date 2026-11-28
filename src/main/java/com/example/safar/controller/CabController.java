package com.example.safar.controller;

import com.example.safar.config.AuthInterceptor;
import com.example.safar.dto.request.AvailabilityRequest;
import com.example.safar.dto.request.CabRequest;
import com.example.safar.dto.request.UpdateLocationRequest;
import com.example.safar.dto.response.CabResponse;
import com.example.safar.enums.Role;
import com.example.safar.model.UserAccount;
import com.example.safar.service.CabService;
import com.example.safar.util.RoleGuard;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/cab")
@RequiredArgsConstructor
public class CabController {

    private final CabService cabService;

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public CabResponse registerCab(@Valid @RequestBody CabRequest request,
                                   @RequestAttribute(AuthInterceptor.ACCOUNT_ATTRIBUTE) UserAccount account) {
        RoleGuard.require(account, Role.DRIVER);
        return cabService.registerCab(request, account.getDriver().getDriverId());
    }

    @GetMapping("/mine")
    public CabResponse myCab(@RequestAttribute(AuthInterceptor.ACCOUNT_ATTRIBUTE) UserAccount account) {
        RoleGuard.require(account, Role.DRIVER);
        return cabService.getMyCab(account.getDriver().getDriverId());
    }

    @PutMapping("/mine")
    public CabResponse updateCab(@Valid @RequestBody CabRequest request,
                                 @RequestAttribute(AuthInterceptor.ACCOUNT_ATTRIBUTE) UserAccount account) {
        RoleGuard.require(account, Role.DRIVER);
        return cabService.updateCab(account.getDriver().getDriverId(), request);
    }

    @PutMapping("/availability")
    public CabResponse setAvailability(@Valid @RequestBody AvailabilityRequest request,
                                       @RequestAttribute(AuthInterceptor.ACCOUNT_ATTRIBUTE) UserAccount account) {
        RoleGuard.require(account, Role.DRIVER);
        return cabService.setAvailability(account.getDriver().getDriverId(), request.getAvailable());
    }

    @PutMapping("/location")
    public CabResponse updateLocation(@RequestBody UpdateLocationRequest request,
                                      @RequestAttribute(AuthInterceptor.ACCOUNT_ATTRIBUTE) UserAccount account) {
        RoleGuard.require(account, Role.DRIVER);
        return cabService.updateLocation(account.getDriver().getDriverId(), request);
    }

    @PostMapping("/heartbeat")
    public CabResponse heartbeat(@RequestAttribute(AuthInterceptor.ACCOUNT_ATTRIBUTE) UserAccount account) {
        RoleGuard.require(account, Role.DRIVER);
        return cabService.heartbeat(account.getDriver().getDriverId());
    }
}
