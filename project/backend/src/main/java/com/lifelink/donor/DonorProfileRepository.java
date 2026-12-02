package com.lifelink.donor;

import com.lifelink.common.BloodGroup;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface DonorProfileRepository {
    Optional<DonorProfile> findById(Long id);
    Optional<DonorProfile> findByUserId(Long userId);
    DonorProfile save(DonorProfile profile);
    Page<DonorProfile> findVisibleToUser(Long userId, Collection<Long> organizationIds, BloodGroup bloodGroup,
            DonorProfile.Availability availability, String city, String state, String search, Pageable pageable);
    Page<DonorProfile> searchAll(BloodGroup bloodGroup, DonorProfile.Availability availability,
            String city, String state, String search, Pageable pageable);
    Page<DonorProfile> searchOwned(Long userId, BloodGroup bloodGroup, DonorProfile.Availability availability,
            String city, String state, String search, Pageable pageable);
    List<DonorProfile> findNearbyOptedIn(String bloodGroup, double originLatitude, double originLongitude,
            double minLatitude, double maxLatitude, double minLongitude, double maxLongitude, double radiusKm,
            Instant freshAfter, Pageable pageable);
}
