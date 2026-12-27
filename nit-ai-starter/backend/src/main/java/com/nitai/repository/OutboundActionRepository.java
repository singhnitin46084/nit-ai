package com.nitai.repository;

import java.util.Optional;
import java.util.List;
import java.util.Set;

import com.nitai.entity.OutboundAction;
import com.nitai.entity.OutboundActionState;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OutboundActionRepository extends JpaRepository<OutboundAction, Long> {

    Optional<OutboundAction> findByRequestingOwnerAndChannelAndIdempotencyKey(
            String requestingOwner, String channel, String idempotencyKey);

    Optional<OutboundAction> findByIdAndRequestingOwner(Long id, String requestingOwner);

    List<OutboundAction> findTop100ByRequestingOwnerAndStateInOrderByCreatedAtDesc(
            String requestingOwner, Set<OutboundActionState> states);

    long countByState(OutboundActionState state);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select action from OutboundAction action where action.id = :id and action.requestingOwner = :owner")
    Optional<OutboundAction> findByIdAndRequestingOwnerForUpdate(
            @Param("id") Long id, @Param("owner") String requestingOwner);
}
