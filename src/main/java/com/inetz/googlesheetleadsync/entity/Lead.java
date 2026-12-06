
package com.inetz.googlesheetleadsync.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.DynamicUpdate;
import java.time.LocalDateTime;

@Entity
@Table(name = "leads")
@Getter
@Setter
@DynamicUpdate

public class Lead {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "lead_id", nullable = false, unique = true)
    private String leadId;

    private String spreadsheetId;
    private String sheetName;
    private String name;

    @Column(nullable = false, unique = true)
    private String phone;

    private String email;
    private String course;
    private LocalDateTime leadCreatedAt;

    // Personal information
    private String city;
    private String college;
    private String qualification;
    private Integer yearOfPassing;

    // Enquiry
    private String leadSource;
    private String learningMode;
    private String primaryCourse;
    private String secondaryCourse;

    private String leadStage = "NEW";

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_to")
    private User assignedCounsellor;

    private Boolean whatsappConsent = false;
    private Boolean emailConsent = false;

    @Column(nullable = false, columnDefinition = "integer default 0")
    private int automaticEmailSentCount;

    @Column(nullable = false, columnDefinition = "integer default 0")
    private int manualEmailSentCount;

    @Column(updatable = false)
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    @PrePersist
    public void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (createdAt == null) createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    public void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
    
    
    public Lead()
    {
    	
    }

	
	public Lead(Long id, String leadId, String spreadsheetId, String sheetName, String name, String phone, String email,
			String course, LocalDateTime leadCreatedAt, String city, String college, String qualification,
			Integer yearOfPassing, String leadSource, String learningMode, String primaryCourse, String secondaryCourse,
			String leadStage, User assignedCounsellor, Boolean whatsappConsent, Boolean emailConsent,
			LocalDateTime createdAt, LocalDateTime updatedAt) {
		super();
		this.id = id;
		this.leadId = leadId;
		this.spreadsheetId = spreadsheetId;
		this.sheetName = sheetName;
		this.name = name;
		this.phone = phone;
		this.email = email;
		this.course = course;
		this.leadCreatedAt = leadCreatedAt;
		this.city = city;
		this.college = college;
		this.qualification = qualification;
		this.yearOfPassing = yearOfPassing;
		this.leadSource = leadSource;
		this.learningMode = learningMode;
		this.primaryCourse = primaryCourse;
		this.secondaryCourse = secondaryCourse;
		this.leadStage = leadStage;
		this.assignedCounsellor = assignedCounsellor;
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

	public String getCourse() {
		return course;
	}

	public void setCourse(String course) {
		this.course = course;
	}

	public LocalDateTime getLeadCreatedAt() {
		return leadCreatedAt;
	}

	public void setLeadCreatedAt(LocalDateTime leadCreatedAt) {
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

	public String getPrimaryCourse() {
		return primaryCourse;
	}

	public void setPrimaryCourse(String primaryCourse) {
		this.primaryCourse = primaryCourse;
	}

	public String getSecondaryCourse() {
		return secondaryCourse;
	}

	public void setSecondaryCourse(String secondaryCourse) {
		this.secondaryCourse = secondaryCourse;
	}

	public String getLeadStage() {
		return leadStage;
	}

	public void setLeadStage(String leadStage) {
		this.leadStage = leadStage;
	}

	public User getAssignedCounsellor() {
		return assignedCounsellor;
	}

	public void setAssignedCounsellor(User assignedCounsellor) {
		this.assignedCounsellor = assignedCounsellor;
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
