
package com.inetz.googlesheetleadsync.model;

import lombok.Getter;
import lombok.Setter;
import java.time.LocalDateTime;

@Getter
@Setter
public class LeadFollowUpModel {

    private Long id;

    private Long leadId;
    private Long assignedTo;

    private String type;
    private LocalDateTime scheduledAt;
    private String status;
    private String remarks;
    private String leadStageAtTime;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime completedAt;

    private Long completedBy;
    private String outcome;
    
    public LeadFollowUpModel()
    {
    	
    }

	public LeadFollowUpModel(Long id, Long leadId, Long assignedTo, String type, LocalDateTime scheduledAt,
			String status, String remarks, String leadStageAtTime, LocalDateTime createdAt, LocalDateTime updatedAt,
			LocalDateTime completedAt, Long completedBy, String outcome) {
		super();
		this.id = id;
		this.leadId = leadId;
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

	public Long getLeadId() {
		return leadId;
	}

	public void setLeadId(Long leadId) {
		this.leadId = leadId;
	}

	public Long getAssignedTo() {
		return assignedTo;
	}

	public void setAssignedTo(Long assignedTo) {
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

	public Long getCompletedBy() {
		return completedBy;
	}

	public void setCompletedBy(Long completedBy) {
		this.completedBy = completedBy;
	}

	public String getOutcome() {
		return outcome;
	}

	public void setOutcome(String outcome) {
		this.outcome = outcome;
	}
    
    
}

