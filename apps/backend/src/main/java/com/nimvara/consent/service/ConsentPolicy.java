package com.nimvara.consent.service;

import com.nimvara.user.model.Jurisdiction;
import com.nimvara.user.model.UserEntity;
import org.springframework.stereotype.Service;

/**
 * Single source of truth for parental consent policy.
 * Determines if consent is required based on user age and jurisdiction.
 */
@Service
public class ConsentPolicy {

    public boolean isConsentRequired(UserEntity user) {
        if (user.getAge() == null) {
            return false;
        }

        int threshold = requiredAgeThreshold(user.getJurisdiction());
        return user.getAge() < threshold;
    }

    public int requiredAgeThreshold(Jurisdiction jurisdiction) {
        if (jurisdiction == null) {
            return requiredAgeThreshold(Jurisdiction.OTHER);
        }

        return switch (jurisdiction) {
            case US -> 13;
            case EU -> 16;
            case OTHER -> 13;
        };
    }
}
