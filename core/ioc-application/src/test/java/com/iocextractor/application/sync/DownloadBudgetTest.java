package com.iocextractor.application.sync;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Timeout(8)
class DownloadBudgetTest {
    private static final Duration LONG_ENOUGH = Duration.ofSeconds(5);

    @Test
    void acceptsAnExactByteAllowanceAndChecksTheFirstChunkOfTheRetry() throws Exception {
        var budget = new DownloadBudget(new DownloadBudget.Limits(4, LONG_ENOUGH, LONG_ENOUGH));
        var destination = new ByteArrayOutputStream();
        budget.copy(new ByteArrayInputStream(new byte[]{1, 2, 3, 4}), destination);
        assertThat(destination.toByteArray()).containsExactly(1, 2, 3, 4);
        var retry = new ByteArrayOutputStream();
        assertThatThrownBy(() -> budget.copy(new ByteArrayInputStream(new byte[]{5}), retry))
                .isInstanceOfSatisfying(DownloadBudget.Exceeded.class,
                        error -> assertThat(error.limit()).isEqualTo(DownloadBudget.Limit.RETRY_BYTES));
        assertThat(retry.size()).isZero();
    }

    @Test
    void aZeroLengthReadDoesNotConsumeTheRemainingByteAllowance() throws Exception {
        var budget = new DownloadBudget(new DownloadBudget.Limits(2, LONG_ENOUGH, LONG_ENOUGH));
        var destination = new ByteArrayOutputStream();
        try (var source = new InputStream() {
            private int reads;

            @Override
            public int read(byte[] buffer) {
                return switch (++reads) {
                    case 1 -> 0;
                    case 2 -> {
                        buffer[0] = 15;
                        buffer[1] = 16;
                        yield 2;
                    }
                    default -> -1;
                };
            }

            @Override
            public int read() {
                throw new AssertionError("Expected a bulk read");
            }
        }) {
            budget.copy(source, destination);
        }

        assertThat(destination.toByteArray()).containsExactly(15, 16);
    }

    @Test
    void rejectsASourceBeyondItsOwnAllowanceBeforeWritingTheExcessChunk() {
        var budget = new DownloadBudget(new DownloadBudget.Limits(2, LONG_ENOUGH, LONG_ENOUGH));
        var destination = new ByteArrayOutputStream();
        assertThatThrownBy(() -> budget.copy(new ByteArrayInputStream(new byte[]{1, 2, 3}), destination))
                .isInstanceOfSatisfying(DownloadBudget.Exceeded.class,
                        error -> assertThat(error.limit()).isEqualTo(DownloadBudget.Limit.SOURCE_BYTES));
        assertThat(destination.size()).isZero();
    }

    @ParameterizedTest
    @CsvSource({"120,5000,ELAPSED", "5000,120,NO_PROGRESS"})
    void interruptsAStalledTransportAndReportsTheOwningDeadline(long elapsedMs, long idleMs,
            DownloadBudget.Limit expected) {
        var budget = new DownloadBudget(new DownloadBudget.Limits(1024, Duration.ofMillis(elapsedMs),
                Duration.ofMillis(idleMs)));
        var returned = new CountDownLatch(1);
        assertThatThrownBy(() -> budget.run(() -> {
            try {
                returned.await(3, TimeUnit.SECONDS);
            } catch (InterruptedException stopped) {
                throw new IllegalStateException("transport owner was stopped", stopped);
            }
            throw new AssertionError("Transport owner remained blocked until the test timeout");
        })).isInstanceOfSatisfying(DownloadBudget.Exceeded.class,
                error -> assertThat(error.limit()).isEqualTo(expected));
        assertThat(Thread.currentThread().isInterrupted()).isFalse();
    }

    @ParameterizedTest
    @CsvSource({"false", "true"})
    void distinguishesATransportFailureFromTheDeadlineThatInterruptedIt(boolean stalled) {
        var allowance = stalled ? Duration.ofMillis(120) : LONG_ENOUGH;
        var budget = new DownloadBudget(new DownloadBudget.Limits(1024, LONG_ENOUGH, allowance));
        var transportFailure = new RemoteTransportException(RemoteErrorKind.TRANSIENT, "connection closed");
        Runnable transport = () -> {
            if (stalled) {
                try {
                    if (!new CountDownLatch(1).await(3, TimeUnit.SECONDS)) {
                        throw new AssertionError("The watchdog did not stop the transport");
                    }
                } catch (InterruptedException stopped) {
                    Thread.currentThread().interrupt();
                }
            }
            throw transportFailure;
        };

        var outcome = org.assertj.core.api.Assertions.catchThrowable(() -> budget.run(transport));

        if (stalled) {
            assertThat(outcome).isInstanceOfSatisfying(DownloadBudget.Exceeded.class,
                    failure -> assertThat(failure.limit()).isEqualTo(DownloadBudget.Limit.NO_PROGRESS));
        } else {
            assertThat(outcome).isSameAs(transportFailure);
        }
        assertThat(Thread.currentThread().isInterrupted()).isFalse();
    }

    @ParameterizedTest
    @CsvSource({"0,1,1", "1,0,1", "1,-1,1", "1,1,0", "1,1,-1"})
    void rejectsEachInvalidDownloadLimit(long bytes, long elapsedMs, long idleMs) {
        assertThatThrownBy(() -> new DownloadBudget.Limits(bytes, Duration.ofMillis(elapsedMs), Duration.ofMillis(idleMs)))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("Download limits must be positive");
    }
}
