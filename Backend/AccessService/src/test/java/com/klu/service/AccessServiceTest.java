package com.klu.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.time.LocalDateTime;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.klu.dto.PlanRequest;
import com.klu.dto.SubscriptionRequest;
import com.klu.entity.SubscriptionPlan;
import com.klu.entity.UserSubscription;
import com.klu.enums.PlanType;
import com.klu.repository.SubscriptionPlanRepository;
import com.klu.repository.UserSubscriptionRepository;

@ExtendWith(MockitoExtension.class)
class AccessServiceTest {

    @Mock
    private SubscriptionPlanRepository planRepository;

    @Mock
    private UserSubscriptionRepository subscriptionRepository;

    @InjectMocks
    private AccessService accessService;

    private SubscriptionPlan testPlan;
    private UserSubscription testSubscription;

    @BeforeEach
    void setUp() {
        testPlan = new SubscriptionPlan();
        testPlan.setId(1L);
        testPlan.setPlanType(PlanType.PREMIUM);
        testPlan.setPrice(29.99);
        testPlan.setCanView(true);
        testPlan.setCanDownload(true);
        testPlan.setCanAccessBooks(true);
        testPlan.setCanAccessJournals(true);
        testPlan.setCanAccessResearch(true);

        testSubscription = new UserSubscription();
        testSubscription.setId(1L);
        testSubscription.setUsername("testuser");
        testSubscription.setPlanType(PlanType.PREMIUM);
        testSubscription.setActive(true);
        testSubscription.setStartDate(LocalDateTime.now().minusDays(5));
        testSubscription.setEndDate(LocalDateTime.now().plusDays(25));
    }

    @Test
    void createPlan_ShouldSaveAndReturnPlan() {
        PlanRequest request = new PlanRequest();
        request.setPlanType(PlanType.PREMIUM);
        request.setPrice(29.99);
        request.setCanView(true);
        request.setCanDownload(true);
        request.setCanAccessBooks(true);
        request.setCanAccessJournals(true);
        request.setCanAccessResearch(true);

        when(planRepository.save(any(SubscriptionPlan.class))).thenAnswer(invocation -> invocation.getArgument(0));

        SubscriptionPlan created = accessService.createPlan(request);

        assertNotNull(created);
        assertEquals(PlanType.PREMIUM, created.getPlanType());
        assertEquals(29.99, created.getPrice());
        assertTrue(created.isCanView());
        assertTrue(created.isCanDownload());
        verify(planRepository).save(any(SubscriptionPlan.class));
    }

    @Test
    void subscribeUser_ShouldCreateActiveOneMonthSubscription() {
        SubscriptionRequest request = new SubscriptionRequest();
        request.setUsername("testuser");
        request.setPlanType(PlanType.PREMIUM);

        when(subscriptionRepository.save(any(UserSubscription.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        UserSubscription result = accessService.subscribeUser(request);

        assertNotNull(result);
        assertEquals("testuser", result.getUsername());
        assertEquals(PlanType.PREMIUM, result.getPlanType());
        assertTrue(result.isActive());
        assertNotNull(result.getStartDate());
        assertNotNull(result.getEndDate());
        verify(subscriptionRepository).save(any(UserSubscription.class));
    }

    @Test
    void canView_WhenSubscriptionActiveAndPlanAllows_ShouldReturnTrue() {
        when(subscriptionRepository.findByUsername("testuser")).thenReturn(Optional.of(testSubscription));
        when(planRepository.findByPlanType(PlanType.PREMIUM)).thenReturn(Optional.of(testPlan));

        boolean canView = accessService.canView("testuser", "BOOK");

        assertTrue(canView);
    }

    @Test
    void canView_WhenNoSubscription_ShouldReturnFalse() {
        when(subscriptionRepository.findByUsername("unknownUser")).thenReturn(Optional.empty());

        boolean canView = accessService.canView("unknownUser", "BOOK");

        assertFalse(canView);
    }

    @Test
    void canView_WhenSubscriptionExpired_ShouldReturnFalse() {
        testSubscription.setEndDate(LocalDateTime.now().minusDays(1));
        when(subscriptionRepository.findByUsername("testuser")).thenReturn(Optional.of(testSubscription));

        boolean canView = accessService.canView("testuser", "BOOK");

        assertFalse(canView);
    }

    @Test
    void canDownload_WhenAllowed_ShouldReturnTrue() {
        when(subscriptionRepository.findByUsername("testuser")).thenReturn(Optional.of(testSubscription));
        when(planRepository.findByPlanType(PlanType.PREMIUM)).thenReturn(Optional.of(testPlan));

        boolean canDownload = accessService.canDownload("testuser", "BOOK");

        assertTrue(canDownload);
    }

    @Test
    void canDownload_WhenPlanDisallows_ShouldReturnFalse() {
        testPlan.setCanDownload(false);
        when(subscriptionRepository.findByUsername("testuser")).thenReturn(Optional.of(testSubscription));
        when(planRepository.findByPlanType(PlanType.PREMIUM)).thenReturn(Optional.of(testPlan));

        boolean canDownload = accessService.canDownload("testuser", "BOOK");

        assertFalse(canDownload);
    }
}
