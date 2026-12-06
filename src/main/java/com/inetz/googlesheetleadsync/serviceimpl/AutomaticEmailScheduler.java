package com.inetz.googlesheetleadsync.serviceimpl;

import com.inetz.googlesheetleadsync.repository.LeadRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnProperty(name = "app.email-automation.enabled", havingValue = "true")
public class AutomaticEmailScheduler {

    private static final Logger log = LoggerFactory.getLogger(AutomaticEmailScheduler.class);
    private static final PageRequest BATCH = PageRequest.of(0, 100);

    private final LeadRepository leads;
    private final GmailSenderServiceImpl gmail;

    public AutomaticEmailScheduler(LeadRepository leads, GmailSenderServiceImpl gmail) {
        this.leads = leads;
        this.gmail = gmail;
    }

    @Scheduled(fixedDelayString = "${app.email-automation.poll-ms:60000}")
    public void sendDueEmails() {
        LocalDateTime now = LocalDateTime.now(ZoneId.of("Asia/Kolkata"));
        long afterId = 0;
        List<Long> ids;
        do {
            ids = leads.findAutomaticEmailCandidates(afterId, BATCH);
            for (Long id : ids) {
                try {
                    for (Long templateId : gmail.dueTemplateIds(id, now)) {
                        try {
                            gmail.sendAutomatic(id, templateId);
                        } catch (RuntimeException exception) {
                            log.error("Could not process template {} for lead {}", templateId, id, exception);
                        }
                    }
                } catch (RuntimeException exception) {
                    log.error("Could not schedule automatic Gmail for lead {}", id, exception);
                }
                afterId = id;
            }
        } while (ids.size() == BATCH.getPageSize());
    }
}
