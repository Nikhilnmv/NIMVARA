package com.nimvara.consent.repository;

import com.nimvara.consent.model.ConsentRequestStatus;
import com.nimvara.consent.model.ParentalConsentRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ParentalConsentRequestRepository extends JpaRepository<ParentalConsentRequest, Long> {
    
    Optional<ParentalConsentRequest> findByUserIdAndStatus(Long userId, ConsentRequestStatus status);
    
    Optional<ParentalConsentRequest> findFirstByUserIdOrderByCreatedAtDesc(Long userId);
}
