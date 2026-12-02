
package com.inetz.googlesheetleadsync.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "counsellors")

public class Counsellor {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(unique = true)
    private String phone;

    @Column(unique = true)
    private String email;

    private boolean active = true;
    private boolean autoAssignmentEnabled = true;

    private LocalDateTime lastAssignedAt;

    @Column(updatable = false)
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    @PrePersist
    public void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = createdAt;
    }

    @PreUpdate
    public void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
    
    
    
   public Counsellor()
   {
	   
   }

   public Counsellor(Long id, String name, String phone, String email, boolean active, boolean autoAssignmentEnabled,
		LocalDateTime lastAssignedAt, LocalDateTime createdAt, LocalDateTime updatedAt) {
	super();
	this.id = id;
	this.name = name;
	this.phone = phone;
	this.email = email;
	this.active = active;
	this.autoAssignmentEnabled = autoAssignmentEnabled;
	this.lastAssignedAt = lastAssignedAt;
	this.createdAt = createdAt;
	this.updatedAt = updatedAt;
   }

   public Long getId() {
	return id;
   }

   public void setId(Long id) {
	this.id = id;
   }

   public String getName() {
	return name;
   }

   public void setName(String name) {
	this.name = name;
   }

   public String getPhone() {
	return phone;
   }

   public void setPhone(String phone) {
	this.phone = phone;
   }

   public String getEmail() {
	return email;
   }

   public void setEmail(String email) {
	this.email = email;
   }

   public boolean isActive() {
	return active;
   }

   public void setActive(boolean active) {
	this.active = active;
   }

   public boolean isAutoAssignmentEnabled() {
	return autoAssignmentEnabled;
   }

   public void setAutoAssignmentEnabled(boolean autoAssignmentEnabled) {
	this.autoAssignmentEnabled = autoAssignmentEnabled;
   }

   public LocalDateTime getLastAssignedAt() {
	return lastAssignedAt;
   }

   public void setLastAssignedAt(LocalDateTime lastAssignedAt) {
	this.lastAssignedAt = lastAssignedAt;
   }

   public LocalDateTime getCreatedAt() {
	return createdAt;
   }

   public void setCreatedAt(LocalDateTime createdAt) {
	this.createdAt = createdAt;
   }

   public LocalDateTime getUpdatedAt() {
	return updatedAt;
   }

   public void setUpdatedAt(LocalDateTime updatedAt) {
	this.updatedAt = updatedAt;
   }
   
   
}
