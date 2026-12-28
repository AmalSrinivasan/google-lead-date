package com.inetz.googlesheetleadsync.serviceimpl;

import com.inetz.googlesheetleadsync.entity.LeadFieldOption;
import com.inetz.googlesheetleadsync.repository.LeadFieldOptionRepository;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class LeadFieldOptionDeleteTests {
    private final LeadFieldOptionRepository repository = mock(LeadFieldOptionRepository.class);
    private final LeadFieldOptionService service = new LeadFieldOptionService(repository);

    @Test
    void deletionDeactivatesAndCanBeRestored() {
        LeadFieldOption option = new LeadFieldOption();
        option.setFieldName("programType");
        option.setValue("Course");
        option.setActive(true);
        when(repository.findById(1L)).thenReturn(Optional.of(option));
        when(repository.saveAndFlush(option)).thenReturn(option);
        service.deactivate(1L);
        assertFalse(option.isActive());
        service.update(1L, null, null, true);
        assertTrue(option.isActive());
        verify(repository, never()).delete(any());
    }

    @Test
    void protectedStatusAndMissingChoiceAreRejected() {
        LeadFieldOption option = new LeadFieldOption();
        option.setFieldName("status");
        option.setValue("PENDING");
        when(repository.findById(2L)).thenReturn(Optional.of(option));
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
            () -> service.deactivate(2L)).getStatusCode());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(ResponseStatusException.class,
            () -> service.deactivate(3L)).getStatusCode());
    }
}
