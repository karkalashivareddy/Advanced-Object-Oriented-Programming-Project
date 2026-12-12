package com.lifelink.reservation;

import com.lifelink.common.ApiResponse;
import com.lifelink.common.PageResponse;
import com.lifelink.reservation.dto.ReservationDtos.CreateRequest;
import com.lifelink.reservation.dto.ReservationDtos.View;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/reservations")
public class ReservationController {
    private final ReservationService service;

    public ReservationController(ReservationService service) {
        this.service = service;
    }

    @GetMapping
    public ApiResponse<PageResponse<View>> list(
            @RequestParam(required = false) Reservation.Status status,
            @RequestParam(required = false) Long organizationId,
            @RequestParam(required = false) Long unitId,
            @RequestParam(required = false) Long requestId,
            @RequestParam(required = false) String search,
            @PageableDefault(size = 20, sort = "expiresAt", direction = Sort.Direction.ASC) Pageable pageable) {
        return ApiResponse.ok(service.list(status, organizationId, unitId, requestId, search, pageable));
    }

    @GetMapping("/{id}")
    public ApiResponse<View> get(@PathVariable Long id) {
        return ApiResponse.ok(service.get(id));
    }

    @PostMapping
    public ApiResponse<View> create(@Valid @RequestBody CreateRequest request) {
        return ApiResponse.ok(service.create(request), "Unit reserved");
    }

    @PostMapping("/{id}/confirm")
    public ApiResponse<View> confirm(@PathVariable Long id) {
        return ApiResponse.ok(service.confirm(id), "Reservation confirmed");
    }

    @PostMapping("/{id}/cancel")
    public ApiResponse<View> cancel(@PathVariable Long id) {
        return ApiResponse.ok(service.cancel(id), "Reservation cancelled");
    }
}
