package com.lifelink.donor;

import com.lifelink.common.BloodGroup;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

@Repository
@Profile("!mongodb")
public class JpaDonorProfileRepositoryAdapter implements DonorProfileRepository {
    private final JpaDonorProfileDataRepository repository;

    public JpaDonorProfileRepositoryAdapter(JpaDonorProfileDataRepository repository) {
        this.repository = repository;
    }

    @Override public Optional<DonorProfile> findById(Long id) { return repository.findById(id); }
    @Override public Optional<DonorProfile> findByUserId(Long userId) { return repository.findByUserId(userId); }
    @Override public DonorProfile save(DonorProfile profile) { return repository.save(profile); }
    @Override public Page<DonorProfile> findVisibleToUser(Long userId, Collection<Long> organizationIds,
            BloodGroup bloodGroup, DonorProfile.Availability availability, String city, String state,
            String search, Pageable pageable) {
        return repository.findVisibleToUser(userId, organizationIds, bloodGroup, availability, city, state, search,
                pageable);
    }
    @Override public Page<DonorProfile> searchAll(BloodGroup bloodGroup, DonorProfile.Availability availability,
            String city, String state, String search, Pageable pageable) {
        return repository.searchAll(bloodGroup, availability, city, state, search, pageable);
    }
    @Override public Page<DonorProfile> searchOwned(Long userId, BloodGroup bloodGroup,
            DonorProfile.Availability availability, String city, String state, String search, Pageable pageable) {
        return repository.searchOwned(userId, bloodGroup, availability, city, state, search, pageable);
    }
    @Override public List<DonorProfile> findNearbyOptedIn(String bloodGroup, double originLatitude,
            double originLongitude, double minLatitude, double maxLatitude, double minLongitude, double maxLongitude,
            double radiusKm, Instant freshAfter, Pageable pageable) {
        return repository.findNearbyOptedIn(bloodGroup, originLatitude, originLongitude, minLatitude, maxLatitude,
                minLongitude, maxLongitude, radiusKm, freshAfter, pageable);
    }
}
