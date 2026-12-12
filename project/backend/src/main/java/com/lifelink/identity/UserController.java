package com.lifelink.identity;

import com.lifelink.common.ApiResponse;
import com.lifelink.common.PageResponse;
import com.lifelink.common.exception.ValidationException;
import com.lifelink.identity.dto.AuthDtos.UserView;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.Map;
import java.util.Set;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users")
public class UserController {
    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 100;
    private static final long MAX_OFFSET = 100_000;
    private static final int MAX_SEARCH_LENGTH = 100;
    private static final Set<String> ALLOWED_SORTS =
            Set.of("id", "email", "fullName", "status", "createdAt", "updatedAt");

    private final UserService service;

    public UserController(UserService service) {
        this.service = service;
    }

    @GetMapping
    public ApiResponse<PageResponse<UserView>> list(@RequestParam(required = false) String search,
                                                     @PageableDefault(size = DEFAULT_PAGE_SIZE) Pageable pageable) {
        validateSearch(search);
        return ApiResponse.ok(service.list(search, validatePageable(pageable)));
    }

    @PatchMapping("/{id}/status")
    public ApiResponse<UserView> changeStatus(@PathVariable("id") Long id,
                                              @Valid @RequestBody StatusRequest request) {
        return ApiResponse.ok(service.changeStatus(id, request.status()), "Status updated");
    }

    private Pageable validatePageable(Pageable pageable) {
        int pageNumber = pageable == null || pageable.isUnpaged() ? 0 : pageable.getPageNumber();
        int requestedSize = pageable == null || pageable.isUnpaged() ? DEFAULT_PAGE_SIZE : pageable.getPageSize();
        int pageSize = Math.max(1, Math.min(requestedSize, MAX_PAGE_SIZE));
        if ((long) pageNumber * pageSize > MAX_OFFSET) {
            throw new ValidationException("User listing page is too far from the start",
                    Map.of("page", "must resolve to an offset of " + MAX_OFFSET + " or less"));
        }

        if (pageable != null && pageable.isPaged()) {
            pageable.getSort().forEach(order -> {
                if (!ALLOWED_SORTS.contains(order.getProperty())) {
                    throw new ValidationException("Unsupported user sort field",
                            Map.of("sort", "must be one of " + String.join(", ", ALLOWED_SORTS)));
                }
            });
            return PageRequest.of(pageNumber, pageSize, pageable.getSort());
        }
        return PageRequest.of(pageNumber, pageSize);
    }

    private void validateSearch(String search) {
        if (search != null && search.length() > MAX_SEARCH_LENGTH) {
            throw new ValidationException("User search is too long",
                    Map.of("search", "must be at most " + MAX_SEARCH_LENGTH + " characters"));
        }
    }

    public record StatusRequest(@NotNull User.Status status) {
    }
}
