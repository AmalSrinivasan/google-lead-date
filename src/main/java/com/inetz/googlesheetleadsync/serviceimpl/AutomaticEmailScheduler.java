package com.inetz.googlesheetleadsync.serviceimpl;

import com.inetz.googlesheetleadsync.repository.LeadFollowUpRepository;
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

    private final LeadFollowUpRepository followUps;
    private final GmailSenderServiceImpl gmail;

    public AutomaticEmailScheduler(LeadFollowUpRepository followUps, GmailSenderServiceImpl gmail) {
        this.followUps = followUps;
        this.gmail = gmail;
    }

    @Scheduled(fixedDelayString = "${app.email-automation.poll-ms:60000}")
    public void sendDueEmails() {
        LocalDateTime now = LocalDateTime.now(ZoneId.of("Asia/Kolkata"));
        long afterId = 0;
        List<Long> ids;
        do {
            ids = followUps.findAutomaticEmailCandidates(afterId, now, BATCH);
            for (Long id : ids) {
                try {
                    gmail.sendAutomatic(id);
                } catch (RuntimeException exception) {
                    log.error("Could not process automatic Gmail follow-up {}", id, exception);
                }
                afterId = id;
            }
        } while (ids.size() == BATCH.getPageSize());
    }
}
