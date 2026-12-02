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

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.stereotype.Service;
import java.time.Instant;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Service for executing polling operations with configurable delays and timeouts.
 * <p>
 * This service provides a generic polling mechanism that repeatedly executes
 * a supplier until a predicate is satisfied or a timeout is reached. It supports
 * both default configuration-based delays and custom per-call delays.
 * <p>
 * The polling process:
 * <ol>
 *   <li>Executes the supplier to get data</li>
 *   <li>Tests the predicate against the data</li>
 *   <li>Returns immediately if predicate is satisfied</li>
 *   <li>Waits for the configured delay and retries</li>
 *   <li>Continues until timeout or predicate satisfaction</li>
 * </ol>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PollingService {

  private final TaskScheduler taskScheduler;

  /**
   * Initial delay between poll attempts in milliseconds.
   * Configured via {@code complete-step-initial-delay} property.
   */
  @Value("${complete-step-initial-delay:0}")
  private final Long pollInitialDelay;

  /**
   * Maximum time to wait for polling to complete in milliseconds.
   * Configured via {@code complete-step-max-delay} property.
   */
  @Value("${complete-step-max-delay:0}")
  private final Long pollMaxDelay;

  /**
   * Polls using default configured delays from application properties.
   * <p>
   * This is a convenience method that uses the delays configured via
   * {@code complete-step-initial-delay} and {@code complete-step-max-delay}.
   *
   * @param supplier        provides data on each poll attempt
   * @param returnPredicate condition that determines when to stop polling and return.
   *                        Returns true when the desired state is reached.
   * @param <T>             the type of data being polled
   * @return the result when predicate is satisfied or timeout is reached
   */
  public <T> T poll(
      @NonNull Supplier<T> supplier,
      @NonNull Predicate<T> returnPredicate) {
    return poll(supplier, returnPredicate, pollInitialDelay, pollMaxDelay);
  }

  /**
   * Polls with custom delays, overriding default configuration.
   * <p>
   * This method repeatedly executes the supplier and tests the predicate until either:
   * <ul>
   *   <li>The predicate returns true (desired state reached)</li>
   *   <li>The maximum delay timeout is reached</li>
   * </ul>
   * <p>
   * If {@code maxDelay} is zero or negative, no polling occurs and the supplier
   * is executed only once.
   *
   * @param supplier        provides data on each poll attempt
   * @param returnPredicate condition that determines when to stop polling and return.
   *                        Returns true when the desired state is reached.
   * @param initialDelay    delay between poll attempts in milliseconds.
   *                        If null, the method uses the default configured value.
   * @param maxDelay        maximum time to poll in milliseconds.
   *                        If null, the method uses the default configured value.
   *                        If zero or negative, no polling occurs.
   * @param <T>             the type of data being polled
   * @return the result when predicate is satisfied or timeout is reached.
   * Returns the last polled result or executes the supplier one final time if no result was cached.
   */
  public <T> T poll(
      @NonNull Supplier<T> supplier,
      @NonNull Predicate<T> returnPredicate,
      @Nullable Long initialDelay,
      @Nullable Long maxDelay) {
    initialDelay = Objects.requireNonNullElse(initialDelay, pollInitialDelay);
    maxDelay = Objects.requireNonNullElse(maxDelay, pollMaxDelay);

    if (maxDelay <= 0) {
      // No polling configured, return steps immediately
      return supplier.get();
    }

    long endTime = System.currentTimeMillis() + maxDelay;
    T resultRef = null;

    // Poll for steps until pending steps are found or timeout is reached
    while (System.currentTimeMillis() < endTime) {
      T result = supplier.get();
      boolean isReturn = returnPredicate.test(result);

      if (isReturn) {
        // Predicate is satisfied, return immediately
        return result;
      }
      resultRef = result;
      long remainingTime = endTime - System.currentTimeMillis();
      try {
        CompletableFuture<Void> delayFuture = new CompletableFuture<>();
        taskScheduler.schedule(
            () -> delayFuture.complete(null),
            Instant.now().plusMillis(Math.min(remainingTime, initialDelay))
        );
        delayFuture.get();
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        break;
      } catch (ExecutionException e) {
        throw new IllegalStateException("Not expecting any exception in empty block of code", e);
      }
    }

    // Timeout reached or interrupted, return current state
    return Objects.nonNull(resultRef) ? resultRef : supplier.get();
  }
}
