package com.inetz.googlesheetleadsync.service;

import com.inetz.googlesheetleadsync.model.GmailSenderModel;

import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface GmailSenderService {

    GmailSenderModel sendEmail(
        Long followUpId,
        String subject,
        String message,
        MultipartFile[] attachments
    );

    GmailSenderModel getById(Long id);

    List<GmailSenderModel> getAll();

    List<GmailSenderModel> getByLead(Long leadId);

    List<GmailSenderModel> getByFollowUp(Long followUpId);

    List<GmailSenderModel> getByRecipient(String email);

    long getMailCount(String email);
}