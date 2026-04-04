package com.alphapaysa.alphapayBootstrap.domain;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "demo_notes")
public class DemoNote {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String message;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected DemoNote() {}

    public DemoNote(String message, Instant createdAt) {
        this.message = message;
        this.createdAt = createdAt;
    }


    public Long getId() { return id; }
    public String getMessage() { return message; }
    public Instant getCreatedAt() { return createdAt; }
}
