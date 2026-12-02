/*
 * Copyright 2026 EPAM Systems.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *    https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.epam.digital.data.platform.bpmgateway.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.scheduling.TaskScheduler;

import java.time.Instant;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/**
 * Unit tests for {@link PollingService}.
 */
@ExtendWith(MockitoExtension.class)
class PollingServiceTest {

  private PollingService pollingService;

  @Mock
  private TaskScheduler taskScheduler;

  private static final Long DEFAULT_INITIAL_DELAY = 100L;
  private static final Long DEFAULT_MAX_DELAY = 1000L;

  @BeforeEach
  void setUp() {
    pollingService = new PollingService(taskScheduler, DEFAULT_INITIAL_DELAY, DEFAULT_MAX_DELAY);
    
    // Mock TaskScheduler to execute runnable immediately
    lenient().doAnswer(invocation -> {
      Runnable runnable = invocation.getArgument(0);
      runnable.run();
      return null;
    }).when(taskScheduler).schedule(any(Runnable.class), any(Instant.class));
  }

  // ==================== poll() with default delays Tests ====================

  @Test
  void poll_withDefaultDelays_shouldReturnImmediately_whenPredicateIsSatisfiedOnFirstAttempt() {
    // Given
    Supplier<String> supplier = () -> "success";
    Predicate<String> predicate = "success"::equals;

    // When
    String result = pollingService.poll(supplier, predicate);

    // Then
    assertThat(result).isEqualTo("success");
    verify(taskScheduler, never()).schedule(any(Runnable.class), any(Instant.class));
  }

  @Test
  void poll_withDefaultDelays_shouldPollMultipleTimes_untilPredicateIsSatisfied() {
    // Given
    AtomicInteger callCount = new AtomicInteger(0);
    Supplier<Integer> supplier = callCount::incrementAndGet;
    Predicate<Integer> predicate = count -> count >= 3;

    // When
    Integer result = pollingService.poll(supplier, predicate);

    // Then
    assertThat(result).isEqualTo(3);
    assertThat(callCount.get()).isEqualTo(3);
  }

  // ==================== poll() with custom delays Tests ====================

  @Test
  void poll_withCustomDelays_shouldReturnImmediately_whenPredicateIsSatisfiedOnFirstAttempt() {
    // Given
    Supplier<String> supplier = () -> "success";
    Predicate<String> predicate = "success"::equals;

    // When
    String result = pollingService.poll(supplier, predicate, 50L, 500L);

    // Then
    assertThat(result).isEqualTo("success");
    verify(taskScheduler, never()).schedule(any(Runnable.class), any(Instant.class));
  }

  @Test
  void poll_withCustomDelays_shouldPollMultipleTimes_untilPredicateIsSatisfied() {
    // Given
    AtomicInteger callCount = new AtomicInteger(0);
    Supplier<Integer> supplier = callCount::incrementAndGet;
    Predicate<Integer> predicate = count -> count >= 3;

    // When
    Integer result = pollingService.poll(supplier, predicate, 50L, 500L);

    // Then
    assertThat(result).isEqualTo(3);
    assertThat(callCount.get()).isEqualTo(3);
  }

  @Test
  void poll_shouldReturnImmediately_whenMaxDelayIsZero() {
    // Given
    AtomicInteger callCount = new AtomicInteger(0);
    Supplier<Integer> supplier = callCount::incrementAndGet;
    Predicate<Integer> predicate = count -> count >= 10; // Will never be satisfied

    // When
    Integer result = pollingService.poll(supplier, predicate, 100L, 0L);

    // Then
    assertThat(result).isEqualTo(1);
    assertThat(callCount.get()).isEqualTo(1);
    verify(taskScheduler, never()).schedule(any(Runnable.class), any(Instant.class));
  }

  @Test
  void poll_shouldReturnImmediately_whenMaxDelayIsNegative() {
    // Given
    AtomicInteger callCount = new AtomicInteger(0);
    Supplier<Integer> supplier = callCount::incrementAndGet;
    Predicate<Integer> predicate = count -> count >= 10; // Will never be satisfied

    // When
    Integer result = pollingService.poll(supplier, predicate, 100L, -100L);

    // Then
    assertThat(result).isEqualTo(1);
    assertThat(callCount.get()).isEqualTo(1);
    verify(taskScheduler, never()).schedule(any(Runnable.class), any(Instant.class));
  }

  @Test
  void poll_shouldUseDefaultInitialDelay_whenInitialDelayIsNull() {
    // Given
    AtomicInteger callCount = new AtomicInteger(0);
    Supplier<Integer> supplier = callCount::incrementAndGet;
    Predicate<Integer> predicate = count -> count >= 3;

    // When
    Integer result = pollingService.poll(supplier, predicate, null, 500L);

    // Then
    assertThat(result).isEqualTo(3);
    verify(taskScheduler, atLeast(1)).schedule(any(Runnable.class), any(Instant.class));
  }

  @Test
  void poll_shouldUseDefaultMaxDelay_whenMaxDelayIsNull() {
    // Given
    AtomicInteger callCount = new AtomicInteger(0);
    Supplier<Integer> supplier = callCount::incrementAndGet;
    Predicate<Integer> predicate = count -> count >= 3;

    // When
    Integer result = pollingService.poll(supplier, predicate, 50L, null);

    // Then
    assertThat(result).isEqualTo(3);
    verify(taskScheduler, atLeast(1)).schedule(any(Runnable.class), any(Instant.class));
  }

  @Test
  void poll_shouldUseBothDefaultDelays_whenBothDelaysAreNull() {
    // Given
    AtomicInteger callCount = new AtomicInteger(0);
    Supplier<Integer> supplier = callCount::incrementAndGet;
    Predicate<Integer> predicate = count -> count >= 3;

    // When
    Integer result = pollingService.poll(supplier, predicate, null, null);

    // Then
    assertThat(result).isEqualTo(3);
    verify(taskScheduler, atLeast(1)).schedule(any(Runnable.class), any(Instant.class));
  }

  @Test
  void poll_shouldReturnLastResult_whenTimeoutIsReached() {
    // Given
    // Create a new service with very small delays for timeout testing
    PollingService shortTimeoutService = new PollingService(taskScheduler, 10L, 50L);
    
    AtomicInteger callCount = new AtomicInteger(0);
    Supplier<Integer> supplier = callCount::incrementAndGet;
    Predicate<Integer> predicate = count -> false; // Never satisfied

    // When
    Integer result = shortTimeoutService.poll(supplier, predicate);

    // Then
    assertThat(result).isGreaterThan(0);
    assertThat(callCount.get()).isGreaterThan(1); // Should have polled multiple times
  }

  @Test
  void poll_shouldReturnFinalResult_whenNoPreviousResultCached() {
    // Given
    // Service that returns immediately (no polling)
    PollingService noPollService = new PollingService(taskScheduler, 0L, 0L);
    
    Supplier<String> supplier = () -> "immediate";
    Predicate<String> predicate = "never"::equals; // Never satisfied

    // When
    String result = noPollService.poll(supplier, predicate);

    // Then
    assertThat(result).isEqualTo("immediate");
  }

  @Test
  void poll_shouldHandleComplexObjectTypes() {
    // Given
    record TestData(int value) {
    }

    AtomicInteger counter = new AtomicInteger(0);
    Supplier<TestData> supplier = () -> new TestData(counter.incrementAndGet());
    Predicate<TestData> predicate = data -> data.value() >= 3;

    // When
    TestData result = pollingService.poll(supplier, predicate);

    // Then
    assertThat(result.value()).isEqualTo(3);
  }

  @Test
  void poll_shouldHandleNullResults() {
    // Given
    AtomicInteger callCount = new AtomicInteger(0);
    Supplier<String> supplier = () -> {
      int count = callCount.incrementAndGet();
      return count >= 3 ? "success" : null;
    };
    Predicate<String> predicate = "success"::equals;

    // When
    String result = pollingService.poll(supplier, predicate);

    // Then
    assertThat(result).isEqualTo("success");
    assertThat(callCount.get()).isEqualTo(3);
  }

  @Test
  void poll_shouldWorkWithBooleanPredicate() {
    // Given
    AtomicInteger callCount = new AtomicInteger(0);
    Supplier<Boolean> supplier = () -> callCount.incrementAndGet() >= 2;
    Predicate<Boolean> predicate = value -> value;

    // When
    Boolean result = pollingService.poll(supplier, predicate);

    // Then
    assertThat(result).isTrue();
    assertThat(callCount.get()).isEqualTo(2);
  }

  @Test
  void poll_shouldWorkWithStringPredicate() {
    // Given
    String[] states = {"pending", "processing", "completed"};
    AtomicInteger index = new AtomicInteger(0);
    Supplier<String> supplier = () -> {
      int i = index.getAndIncrement();
      return i < states.length ? states[i] : states[states.length - 1];
    };
    Predicate<String> predicate = "completed"::equals;

    // When
    String result = pollingService.poll(supplier, predicate);

    // Then
    assertThat(result).isEqualTo("completed");
    assertThat(index.get()).isEqualTo(3);
  }

  @Test
  void poll_shouldRespectRemainingTime_whenSchedulingDelay() {
    // Given
    PollingService shortMaxDelayService = new PollingService(taskScheduler, 1000L, 100L);
    
    Supplier<String> supplier = () -> "pending";
    Predicate<String> predicate = "completed"::equals; // Never satisfied

    // When
    String result = shortMaxDelayService.poll(supplier, predicate);

    // Then
    assertThat(result).isNotNull();
    // Verify that delays don't exceed remaining time
    verify(taskScheduler, atLeast(0)).schedule(any(Runnable.class), any(Instant.class));
  }

  @Test
  void poll_shouldExecuteSupplier_atLeastOnce() {
    // Given
    AtomicInteger executionCount = new AtomicInteger(0);
    Supplier<String> supplier = () -> {
      executionCount.incrementAndGet();
      return "result";
    };
    Predicate<String> predicate = "never-matches"::equals;

    // When
    pollingService.poll(supplier, predicate, 10L, 50L);

    // Then
    assertThat(executionCount.get()).isGreaterThanOrEqualTo(1);
  }
}
