package com.iocextractor.adapter.in.cli;

import com.iocextractor.application.dataframeimport.ImportStatusUnavailableException;
import com.iocextractor.application.port.in.dataframeimport.QueryDataframeImportStatusUseCase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import picocli.CommandLine;

import java.io.PrintWriter;
import java.io.StringWriter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ImportStatusCommandTest {

    @Test
    void unavailableStatusHasOneSafeErrorAndNoSummary() {
        var beans = new DefaultListableBeanFactory();
        beans.registerSingleton("status", (QueryDataframeImportStatusUseCase) () -> {
            throw new ImportStatusUnavailableException(ImportStatusUnavailableException.Reason.INVALID_DATA);
        });
        var output = new StringWriter();
        var error = new StringWriter();
        var command = new ImportStatusCommand(beans.getBeanProvider(QueryDataframeImportStatusUseCase.class));

        int exit = new CommandLine(command).setOut(new PrintWriter(output)).setErr(new PrintWriter(error)).execute();

        assertThat(exit).isEqualTo(1);
        assertThat(output.toString()).isEmpty();
        assertThat(error.toString()).isEqualTo("IMPORT.STATUS_UNAVAILABLE Managed import status is unavailable%n".formatted());
    }

    @Test
    void disabledImportAndUnrelatedFailuresRemainDistinct() {
        var beans = new DefaultListableBeanFactory();
        var command = new ImportStatusCommand(beans.getBeanProvider(QueryDataframeImportStatusUseCase.class));
        assertThatThrownBy(command::call).isInstanceOf(IllegalStateException.class)
                .hasMessage("Managed dataframe import status is not enabled");
        var failure = new IllegalArgumentException("unrelated");
        beans.registerSingleton("status", (QueryDataframeImportStatusUseCase) () -> { throw failure; });
        assertThatThrownBy(command::call).isSameAs(failure);
    }
}
