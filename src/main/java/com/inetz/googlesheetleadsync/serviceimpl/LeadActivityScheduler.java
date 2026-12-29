package com.inetz.googlesheetleadsync.serviceimpl;

import com.inetz.googlesheetleadsync.repository.LeadRepository;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@EnableScheduling
public class LeadActivityScheduler {
    private static final Logger log = LoggerFactory.getLogger(LeadActivityScheduler.class);
    private final LeadRepository leads;
    private final LeadActivityService activity;

    public LeadActivityScheduler(LeadRepository leads, LeadActivityService activity) {
        this.leads = leads;
        this.activity = activity;
    }

    @Scheduled(fixedDelayString = "${app.lead-activity.poll-ms:3600000}")
    public void checkActivity() {
        long after = 0;
        List<Long> ids;
        do {
            ids = leads.findIdsAfter(after, PageRequest.of(0, 100));
            for (Long id : ids) {
                try { activity.recalculate(id); }
                catch (RuntimeException ex) { log.error("Could not update activity for lead {}", id, ex); }
                after = id;
            }
        } while (ids.size() == 100);
    }
}
