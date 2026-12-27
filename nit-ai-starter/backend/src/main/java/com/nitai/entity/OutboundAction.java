package com.nitai.entity;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(name = "outbound_actions", uniqueConstraints = @UniqueConstraint(
        name = "uq_outbound_actions_owner_channel_key",
        columnNames = {"requesting_owner", "channel", "idempotency_key"}))
public class OutboundAction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "message_id", nullable = false)
    private Long messageId;

    @Column(nullable = false, length = 16)
    private String channel;

    @Column(name = "requesting_owner", nullable = false, length = 255)
    private String requestingOwner;

    @Column(name = "idempotency_key", nullable = false, length = 128)
    private String idempotencyKey;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private OutboundActionState state;

    @Column(name = "provider_reference", length = 64)
    private String providerReference;

    @Column(name = "failure_code", length = 40)
    private String failureCode;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Column(name = "reconciled_at")
    private LocalDateTime reconciledAt;

    protected OutboundAction() {
    }

    public OutboundAction(Long messageId, String channel, String requestingOwner, String idempotencyKey) {
        this.messageId = messageId;
        this.channel = channel;
        this.requestingOwner = requestingOwner;
        this.idempotencyKey = idempotencyKey;
        this.state = OutboundActionState.DISPATCHING;
    }

    @PrePersist
    void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public Long getMessageId() {
        return messageId;
    }

    public String getChannel() {
        return channel;
    }

    public String getRequestingOwner() {
        return requestingOwner;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public OutboundActionState getState() {
        return state;
    }

    public void setState(OutboundActionState state) {
        this.state = state;
    }

    public String getProviderReference() {
        return providerReference;
    }

    public void setProviderReference(String providerReference) {
        this.providerReference = providerReference;
    }

    public String getFailureCode() {
        return failureCode;
    }

    public void setFailureCode(String failureCode) {
        this.failureCode = failureCode;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public LocalDateTime getReconciledAt() {
        return reconciledAt;
    }

    public void setReconciledAt(LocalDateTime reconciledAt) {
        this.reconciledAt = reconciledAt;
    }
}
