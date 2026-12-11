package com.lifelink.allocation;

import static org.assertj.core.api.Assertions.assertThat;

import com.lifelink.common.BloodGroup;
import com.lifelink.common.ComponentType;
import com.lifelink.inventory.BloodUnit;
import com.lifelink.organization.Organization;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class FefoStrategyTest {
    private final FefoStrategy strategy = new FefoStrategy((requested, candidate) -> requested == candidate);
    private final Organization organization = new Organization("Test Blood Bank", Organization.Type.BLOOD_BANK,
            "TEST-001", "Test City", "Test State", "bank@example.test", null, null);
    private final Instant collectedAt = Instant.now().minusSeconds(86_400L);

    @Test
    void eligibleUnitsAreRankedByEarliestExpiryFirst() {
        var later = unit("LATER", ComponentType.RED_CELLS, BloodGroup.O_POSITIVE,
                collectedAt.plusSeconds(86_400L * 30));
        var sooner = unit("SOONER", ComponentType.RED_CELLS, BloodGroup.O_POSITIVE,
                collectedAt.plusSeconds(86_400L * 10));
        later.release(Instant.now());
        sooner.release(Instant.now());

        var result = strategy.evaluate(new AllocationContext(BloodGroup.O_POSITIVE,
                ComponentType.RED_CELLS, 1, null), List.of(later, sooner));

        assertThat(result).extracting(AllocationCandidate::eligible).containsExactly(true, true);
        assertThat(result).extracting(candidate -> candidate.unit().unitNumber()).containsExactly("SOONER", "LATER");
        assertThat(result).extracting(AllocationCandidate::rank).containsExactly(1, 2);
    }

    @Test
    void incompatibleOrUnreleasedUnitsAreNotEligible() {
        var incompatible = unit("INCOMPATIBLE", ComponentType.RED_CELLS, BloodGroup.A_POSITIVE,
                collectedAt.plusSeconds(86_400L * 20));
        var unreleased = unit("UNRELEASED", ComponentType.RED_CELLS, BloodGroup.O_POSITIVE,
                collectedAt.plusSeconds(86_400L * 21));
        incompatible.release(Instant.now());

        var result = strategy.evaluate(new AllocationContext(BloodGroup.O_POSITIVE,
                ComponentType.RED_CELLS, 1, null), List.of(unreleased, incompatible));

        assertThat(result).extracting(AllocationCandidate::eligible).containsExactly(false, false);
        assertThat(result).filteredOn(candidate -> candidate.unit().unitNumber().equals("INCOMPATIBLE"))
                .singleElement().satisfies(candidate -> assertThat(candidate.rejectionReasons())
                        .contains("Configured compatibility rule does not match requested group"));
        assertThat(result).filteredOn(candidate -> candidate.unit().unitNumber().equals("UNRELEASED"))
                .singleElement().satisfies(candidate -> assertThat(candidate.rejectionReasons())
                        .contains("Unit has not been released by authorized staff"));
    }

    private BloodUnit unit(String number, ComponentType component, BloodGroup group, Instant expiry) {
        return new BloodUnit(number, group, component, collectedAt, expiry,
                "Cold room A", organization, null);
    }
}
