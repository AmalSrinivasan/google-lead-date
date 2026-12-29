package com.inetz.googlesheetleadsync.serviceimpl;

import com.inetz.googlesheetleadsync.entity.LeadFollowUp;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class LeadActivityTests {
    private final LocalDateTime start = LocalDateTime.of(2026, 11, 1, 10, 0);

    private LeadFollowUp followUp(int day, String outcome, String stage, String remarks) {
        LeadFollowUp f = new LeadFollowUp();
        f.setCompletedAt(start.plusDays(day));
        f.setOutcome(outcome);
        f.setLeadStageAtTime(stage);
        f.setRemarks(remarks);
        return f;
    }

    @Test
    void mixedUnansweredCallsBecomeInactiveAfterFifteenDays() {
        var history = List.of(followUp(0, "RNR", null, null), followUp(4, "Cut Call", null, null));
        assertEquals("ACTIVE", LeadActivityService.evaluate(history, start.plusDays(15).minusSeconds(1)));
        assertEquals("INACTIVE", LeadActivityService.evaluate(history, start.plusDays(15)));
    }

    @Test
    void answeredCallRestartsPeriodOnlyAfterNextFailedCall() {
        var history = List.of(followUp(0, "RNR", null, null), followUp(4, "Answered", null, null),
            followUp(6, "Cut Call", null, null));
        assertEquals("ACTIVE", LeadActivityService.evaluate(history, start.plusDays(20)));
        assertEquals("INACTIVE", LeadActivityService.evaluate(history, start.plusDays(21)));
    }

    @Test
    void immediateOutcomesAndUnknownRemarks() {
        assertEquals("INACTIVE", LeadActivityService.evaluate(List.of(followUp(0, null, "Not Interested", null)), start));
        assertEquals("INACTIVE", LeadActivityService.evaluate(List.of(followUp(0, null, null, "joined somewhere")), start));
        assertEquals("INACTIVE", LeadActivityService.evaluate(List.of(followUp(0, "Blocked", null, null)), start));
        assertNull(LeadActivityService.evaluate(List.of(followUp(0, null, null, "not RNR, student answered")), start.plusDays(20)));
        assertNull(LeadActivityService.evaluate(List.of(followUp(0, "RNR", "Answered", null)), start.plusDays(20)));
    }
}
