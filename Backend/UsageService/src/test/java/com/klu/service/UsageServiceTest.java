package com.klu.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;

import com.klu.dto.BookUsageStatsResponse;
import com.klu.dto.ReadingHistoryResponse;
import com.klu.dto.UsageRecordRequest;
import com.klu.dto.UserUsageStatsResponse;
import com.klu.entity.ReadingHistory;
import com.klu.repository.ReadingHistoryRepository;

@ExtendWith(MockitoExtension.class)
class UsageServiceTest {

    @Mock
    private ReadingHistoryRepository repository;

    @InjectMocks
    private UsageServiceImpl usageService;

    private ReadingHistory testHistory;

    @BeforeEach
    void setUp() {
        testHistory = new ReadingHistory();
        testHistory.setId(1L);
        testHistory.setUserId("testuser");
        testHistory.setBookId(101L);
        testHistory.setBookTitle("Spring Boot in Action");
        testHistory.setDurationMinutes(45);
        testHistory.setAccessDate(LocalDateTime.now());
    }

    @Test
    void recordUsage_WithAuthenticatedUser_ShouldRecordAndReturnResponse() {
        UsageRecordRequest request = new UsageRecordRequest();
        request.setBookId(101L);
        request.setBookTitle("Spring Boot in Action");
        request.setDurationMinutes(45);

        when(repository.save(any(ReadingHistory.class))).thenAnswer(invocation -> {
            ReadingHistory h = invocation.getArgument(0);
            h.setId(1L);
            return h;
        });
        when(repository.countByUserIdAndBookId("testuser", 101L)).thenReturn(3L);

        ReadingHistoryResponse response = usageService.recordUsage(request, "testuser");

        assertNotNull(response);
        assertEquals("testuser", response.getUserId());
        assertEquals(101L, response.getBookId());
        assertEquals("Spring Boot in Action", response.getBookTitle());
        assertEquals(45, response.getDurationMinutes());
        assertEquals(3L, response.getUserBookAccessCount());
        verify(repository).save(any(ReadingHistory.class));
    }

    @Test
    void recordUsage_WithoutUserId_ShouldThrowIllegalArgumentException() {
        UsageRecordRequest request = new UsageRecordRequest();
        request.setBookId(101L);

        assertThrows(IllegalArgumentException.class, () -> {
            usageService.recordUsage(request, null);
        });
        verify(repository, never()).save(any());
    }

    @Test
    void getUserReadingHistory_AsOwner_ShouldReturnHistory() {
        when(repository.findByUserIdOrderByAccessDateDesc("testuser")).thenReturn(List.of(testHistory));
        when(repository.countByUserIdAndBookId("testuser", 101L)).thenReturn(1L);

        List<ReadingHistoryResponse> history = usageService.getUserReadingHistory("testuser", "testuser", false);

        assertNotNull(history);
        assertEquals(1, history.size());
        assertEquals("Spring Boot in Action", history.get(0).getBookTitle());
    }

    @Test
    void getUserReadingHistory_AsDifferentUserNonAdmin_ShouldThrowAccessDeniedException() {
        assertThrows(AccessDeniedException.class, () -> {
            usageService.getUserReadingHistory("otheruser", "testuser", false);
        });
        verify(repository, never()).findByUserIdOrderByAccessDateDesc(anyString());
    }

    @Test
    void getUserReadingHistory_AsAdmin_ShouldReturnHistory() {
        when(repository.findByUserIdOrderByAccessDateDesc("otheruser")).thenReturn(List.of(testHistory));
        when(repository.countByUserIdAndBookId("otheruser", 101L)).thenReturn(1L);

        List<ReadingHistoryResponse> history = usageService.getUserReadingHistory("otheruser", "adminuser", true);

        assertNotNull(history);
        assertEquals(1, history.size());
    }

    @Test
    void getBookUsageStats_ShouldReturnAggregatedStats() {
        when(repository.countByBookId(101L)).thenReturn(15L);
        when(repository.sumDurationByBookId(101L)).thenReturn(320L);
        when(repository.countDistinctUsersByBookId(101L)).thenReturn(5L);
        when(repository.findLatestTitleByBookId(eq(101L), any(Pageable.class))).thenReturn(List.of("Spring Boot in Action"));

        BookUsageStatsResponse stats = usageService.getBookUsageStats(101L);

        assertNotNull(stats);
        assertEquals(101L, stats.getBookId());
        assertEquals("Spring Boot in Action", stats.getBookTitle());
        assertEquals(15L, stats.getTotalAccessCount());
        assertEquals(320L, stats.getTotalReadingDurationMinutes());
        assertEquals(5L, stats.getUniqueReadersCount());
    }

    @Test
    void getUserUsageStats_ShouldReturnUserAggregatedStats() {
        when(repository.countDistinctBooksByUserId("testuser")).thenReturn(4L);
        when(repository.countByUserId("testuser")).thenReturn(12L);
        when(repository.sumDurationByUserId("testuser")).thenReturn(240L);
        when(repository.findMostReadBookIdsByUserId(eq("testuser"), any(Pageable.class))).thenReturn(List.of(101L));
        when(repository.findLatestTitleByBookId(eq(101L), any(Pageable.class))).thenReturn(List.of("Spring Boot in Action"));

        UserUsageStatsResponse stats = usageService.getUserUsageStats("testuser", "testuser", false);

        assertNotNull(stats);
        assertEquals("testuser", stats.getUserId());
        assertEquals(4L, stats.getTotalBooksRead());
        assertEquals(12L, stats.getTotalAccessCount());
        assertEquals(240L, stats.getTotalReadingDurationMinutes());
        assertEquals(101L, stats.getMostReadBookId());
        assertEquals("Spring Boot in Action", stats.getMostReadBookTitle());
    }
}
