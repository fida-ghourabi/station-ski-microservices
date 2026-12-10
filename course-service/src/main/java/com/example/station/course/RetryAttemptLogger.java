package com.example.station.course;

import io.github.resilience4j.retry.RetryRegistry;
import io.github.resilience4j.retry.event.RetryOnRetryEvent;
import org.springframework.beans.factory.annotation.Autowired;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class RetryAttemptLogger {
    private static final Logger LOGGER = LoggerFactory.getLogger(RetryAttemptLogger.class);

    @Autowired
    private RetryAttemptLogger(RetryRegistry retries) {
        retries.retry("instructorService").getEventPublisher()
                .onRetry(RetryAttemptLogger::logRetry);
        retries.retry("pisteService").getEventPublisher()
                .onRetry(RetryAttemptLogger::logRetry);
    }

    private static void logRetry(RetryOnRetryEvent event) {
        LOGGER.info("RETRY_ATTEMPT service={} retry={} waitMs={} cause={}",
                event.getName(), event.getNumberOfRetryAttempts(), event.getWaitInterval().toMillis(),
                event.getLastThrowable().getClass().getSimpleName());
    }
}
