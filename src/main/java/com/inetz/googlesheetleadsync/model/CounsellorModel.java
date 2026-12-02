
package com.inetz.googlesheetleadsync.model;

import lombok.Getter;
import lombok.Setter;
import java.time.LocalDateTime;


public class CounsellorModel {

    private Long id;
    private String name;
    private String phone;
    private String email;

    private Boolean active;
    private Boolean autoAssignmentEnabled;

    private LocalDateTime lastAssignedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    
    public CounsellorModel()
    {
    	
    }

	public CounsellorModel(Long id, String name, String phone, String email, Boolean active,
			Boolean autoAssignmentEnabled, LocalDateTime lastAssignedAt, LocalDateTime createdAt,
			LocalDateTime updatedAt) {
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

	public Boolean getActive() {
		return active;
	}

	public void setActive(Boolean active) {
		this.active = active;
	}

	public Boolean getAutoAssignmentEnabled() {
		return autoAssignmentEnabled;
	}

	public void setAutoAssignmentEnabled(Boolean autoAssignmentEnabled) {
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
