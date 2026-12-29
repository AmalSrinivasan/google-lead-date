
package com.inetz.googlesheetleadsync.model;

import lombok.Getter;
import lombok.Setter;
import java.time.LocalDateTime;

@Getter
@Setter
public class LeadModel {

    private Long id;
    private String leadId;
    private String spreadsheetId;
    private String sheetName;
    private String name;
    private String phone;
    private String email;
    private String leadCreatedAt;

    private String city;
    private String college;
    private String qualification;
    private Integer yearOfPassing;

    private String leadSource;
    private String learningMode;
    private String domain;
    private String programType;
    private String duration;
    @com.fasterxml.jackson.annotation.JsonProperty(access = com.fasterxml.jackson.annotation.JsonProperty.Access.READ_ONLY)
    private java.math.BigDecimal aiRating;

    private String leadStage;
    @com.fasterxml.jackson.annotation.JsonProperty(access = com.fasterxml.jackson.annotation.JsonProperty.Access.READ_ONLY)
    private String activityStatus;
    private Long assignedTo;

    private Boolean whatsappConsent;
    private Boolean emailConsent;
    private Integer automaticEmailSentCount;
    private Integer manualEmailSentCount;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    
    public LeadModel()
    {
    	
    }

	public LeadModel(Long id, String leadId, String spreadsheetId, String sheetName, String name, String phone,
			String email, String leadCreatedAt, String city, String college, String qualification,
			Integer yearOfPassing, String leadSource, String learningMode, String domain, String programType,
			String leadStage, Long assignedTo, Boolean whatsappConsent, Boolean emailConsent, LocalDateTime createdAt,
			LocalDateTime updatedAt) {
		super();
		this.id = id;
		this.leadId = leadId;
		this.spreadsheetId = spreadsheetId;
		this.sheetName = sheetName;
		this.name = name;
		this.phone = phone;
		this.email = email;
		this.leadCreatedAt = leadCreatedAt;
		this.city = city;
		this.college = college;
		this.qualification = qualification;
		this.yearOfPassing = yearOfPassing;
		this.leadSource = leadSource;
		this.learningMode = learningMode;
		this.domain = domain;
		this.programType = programType;
		this.leadStage = leadStage;
		this.assignedTo = assignedTo;
		this.whatsappConsent = whatsappConsent;
		this.emailConsent = emailConsent;
		this.createdAt = createdAt;
		this.updatedAt = updatedAt;
	}

	public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public String getLeadId() {
		return leadId;
	}

	public void setLeadId(String leadId) {
		this.leadId = leadId;
	}

	public String getSpreadsheetId() {
		return spreadsheetId;
	}

	public void setSpreadsheetId(String spreadsheetId) {
		this.spreadsheetId = spreadsheetId;
	}

	public String getSheetName() {
		return sheetName;
	}

	public void setSheetName(String sheetName) {
		this.sheetName = sheetName;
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

	public String getLeadCreatedAt() {
		return leadCreatedAt;
	}

	public void setLeadCreatedAt(String leadCreatedAt) {
		this.leadCreatedAt = leadCreatedAt;
	}

	public String getCity() {
		return city;
	}

	public void setCity(String city) {
		this.city = city;
	}

	public String getCollege() {
		return college;
	}

	public void setCollege(String college) {
		this.college = college;
	}

	public String getQualification() {
		return qualification;
	}

	public void setQualification(String qualification) {
		this.qualification = qualification;
	}

	public Integer getYearOfPassing() {
		return yearOfPassing;
	}

	public void setYearOfPassing(Integer yearOfPassing) {
		this.yearOfPassing = yearOfPassing;
	}

	public String getLeadSource() {
		return leadSource;
	}

	public void setLeadSource(String leadSource) {
		this.leadSource = leadSource;
	}

	public String getLearningMode() {
		return learningMode;
	}

	public void setLearningMode(String learningMode) {
		this.learningMode = learningMode;
	}

	public String getLeadStage() {
		return leadStage;
	}

	public void setLeadStage(String leadStage) {
		this.leadStage = leadStage;
	}

	public Long getAssignedTo() {
		return assignedTo;
	}

	public void setAssignedTo(Long assignedTo) {
		this.assignedTo = assignedTo;
	}

	public Boolean getWhatsappConsent() {
		return whatsappConsent;
	}

	public void setWhatsappConsent(Boolean whatsappConsent) {
		this.whatsappConsent = whatsappConsent;
	}

	public Boolean getEmailConsent() {
		return emailConsent;
	}

	public void setEmailConsent(Boolean emailConsent) {
		this.emailConsent = emailConsent;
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
