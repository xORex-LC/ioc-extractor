package com.iocextractor.application.port.out.dataframeimport;

import com.iocextractor.application.dataframeimport.ImportStatusUnavailableException;
import com.iocextractor.application.dataframeimport.model.ImportDeliveryStatus;

/** Driven port for indexed, bounded and value-free import status aggregates. */
public interface ImportStatusReader {

    /**
     * Reads aggregate state without exposing locators, digests, filenames or IOC values.
     *
     * <p>Counts and the earliest nonterminal delivery can reflect different commits.
     * Observation neither advances the queue nor starts recovery or replay.</p>
     *
     * @return aggregate status with no head fields for an empty queue and no delay
     *         for a head without a retry deadline
     * @throws ImportStatusUnavailableException if access fails or the result cannot be decoded
     */
    ImportDeliveryStatus readStatus();
}
