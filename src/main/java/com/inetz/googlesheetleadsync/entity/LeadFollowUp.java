
package com.inetz.googlesheetleadsync.entity;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;


@Entity
@Table(name = "lead_follow_up")

public class LeadFollowUp {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "lead_id", nullable = false)
    private Lead lead;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "assigned_to", nullable = false)
    private Counsellor assignedTo;

    // Call, WhatsApp, Email, Meeting
    @Column(nullable = false)
    private String type;

    private LocalDateTime scheduledAt;

    // Pending, Completed, Cancelled
    private String status = "PENDING";

    @Column(columnDefinition = "TEXT")
    private String remarks;

    private String leadStageAtTime;

    @Column(updatable = false)
    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    private LocalDateTime completedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "completed_by")
    private Counsellor completedBy;

    // Answered, Not Answered, Interested, etc.
    private String outcome;

    @PrePersist
    public void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = createdAt;
    }

    @PreUpdate
    public void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
    
    public LeadFollowUp()
    {
    	
    }

	public LeadFollowUp(Long id, Lead lead, Counsellor assignedTo, String type, LocalDateTime scheduledAt,
			String status, String remarks, String leadStageAtTime, LocalDateTime createdAt, LocalDateTime updatedAt,
			LocalDateTime completedAt, Counsellor completedBy, String outcome) {
		super();
		this.id = id;
		this.lead = lead;
		this.assignedTo = assignedTo;
		this.type = type;
		this.scheduledAt = scheduledAt;
		this.status = status;
		this.remarks = remarks;
		this.leadStageAtTime = leadStageAtTime;
		this.createdAt = createdAt;
		this.updatedAt = updatedAt;
		this.completedAt = completedAt;
		this.completedBy = completedBy;
		this.outcome = outcome;
	}

	public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public Lead getLead() {
		return lead;
	}

	public void setLead(Lead lead) {
		this.lead = lead;
	}

	public Counsellor getAssignedTo() {
		return assignedTo;
	}

	public void setAssignedTo(Counsellor assignedTo) {
		this.assignedTo = assignedTo;
	}

	public String getType() {
		return type;
	}

	public void setType(String type) {
		this.type = type;
	}

	public LocalDateTime getScheduledAt() {
		return scheduledAt;
	}

	public void setScheduledAt(LocalDateTime scheduledAt) {
		this.scheduledAt = scheduledAt;
	}

	public String getStatus() {
		return status;
	}

	public void setStatus(String status) {
		this.status = status;
	}

	public String getRemarks() {
		return remarks;
	}

	public void setRemarks(String remarks) {
		this.remarks = remarks;
	}

	public String getLeadStageAtTime() {
		return leadStageAtTime;
	}

	public void setLeadStageAtTime(String leadStageAtTime) {
		this.leadStageAtTime = leadStageAtTime;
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

	public LocalDateTime getCompletedAt() {
		return completedAt;
	}

	public void setCompletedAt(LocalDateTime completedAt) {
		this.completedAt = completedAt;
	}

	public Counsellor getCompletedBy() {
		return completedBy;
	}

	public void setCompletedBy(Counsellor completedBy) {
		this.completedBy = completedBy;
	}

	public String getOutcome() {
		return outcome;
	}

	public void setOutcome(String outcome) {
		this.outcome = outcome;
	}
    
    
    
}
