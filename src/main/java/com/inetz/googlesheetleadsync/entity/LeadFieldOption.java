package com.inetz.googlesheetleadsync.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "lead_field_options", uniqueConstraints = @UniqueConstraint(columnNames = {"field_name", "option_value"}))
@Getter @Setter
public class LeadFieldOption {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "field_name", nullable = false, length = 40)
    private String fieldName;
    @Column(name = "option_value", nullable = false, length = 255)
    private String value;
    @Column(nullable = false)
    private boolean active = true;
    @Column(nullable = false)
    private int displayOrder;
}
