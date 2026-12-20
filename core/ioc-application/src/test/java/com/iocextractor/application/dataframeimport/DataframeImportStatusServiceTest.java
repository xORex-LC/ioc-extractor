package com.iocextractor.application.dataframeimport;

import com.iocextractor.application.dataframeimport.model.ImportDeliverySequence;
import com.iocextractor.application.dataframeimport.model.ImportDeliveryState;
import com.iocextractor.application.dataframeimport.model.ImportDeliveryStatus;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DataframeImportStatusServiceTest {

    @Test
    void neverRetriesOrReturnsAStaleSummaryOnFailure() {
        var calls = new AtomicInteger();
        var failure = new ImportStatusUnavailableException(ImportStatusUnavailableException.Reason.ACCESS);
        var service = new DataframeImportStatusService(() -> switch (calls.incrementAndGet()) {
            case 1 -> observed(Optional.empty());
            case 2 -> throw failure;
            default -> observed(Optional.of(Duration.ZERO));
        });

        assertThat(service.status().headRetryDelay()).isEmpty();
        assertThatThrownBy(service::status).isSameAs(failure);
        assertThat(calls.get()).isEqualTo(2);
        assertThat(service.status().headRetryDelay()).contains(Duration.ZERO);
        assertThat(calls.get()).isEqualTo(3);
    }

    private static ImportDeliveryStatus observed(Optional<Duration> delay) {
        return new ImportDeliveryStatus(Map.of(ImportDeliveryState.CLAIMING, 1L),
                Optional.of(new ImportDeliverySequence(1)), Optional.of(ImportDeliveryState.CLAIMING),
                Optional.of(Duration.ofSeconds(10)), 0, delay, Optional.empty(), true);
    }
}
