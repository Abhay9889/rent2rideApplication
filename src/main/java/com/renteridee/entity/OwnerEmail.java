package com.renteridee.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Developer-managed registry of fleet owner email addresses.
 * Only ROLE_DEVELOPER users may add/remove rows here; when a registered email
 * signs up or logs in it is automatically granted ROLE_OWNER.
 */
@Entity
@Table(name = "owner_emails")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OwnerEmail {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, unique = true)
    private String email;

    private String displayName;

    private String note;

    @Builder.Default
    private Boolean isActive = true;

    @Column(name = "added_by")
    private String addedBy;

    @CreationTimestamp
    @Column(name = "created_at")
    private LocalDateTime createdAt;
}
