package com.iocextractor.application.pipeline.stage;

import com.iocextractor.diagnostics.codes.PipelineDiagnosticCodes;
import com.iocextractor.application.port.out.artifact.DocumentSourceWorkspace;
import com.iocextractor.application.port.out.observability.PipelineDecisionTracer;
import com.iocextractor.platform.diagnostics.DiagnosticFactory;
import com.iocextractor.platform.diagnostics.result.BoundedDiagnosticCollector;
import com.iocextractor.domain.extract.ExtractionDecisionStatus;
import com.iocextractor.domain.extract.IndicatorExtractor;
import com.iocextractor.platform.etl.Envelope;
import com.iocextractor.platform.etl.Stage;
import com.iocextractor.platform.etl.StageId;

/** Performs global priority selection with disk-owned decisions and overlap state. */
public record ExtractSourceStreamStage(IndicatorExtractor extractor, DiagnosticFactory diagnostics,
        PipelineDecisionTracer tracer, int diagnosticLimit)
        implements Stage<DocumentSourceWorkspace, DocumentSourceWorkspace> {
    public StageId name() { return StageNames.EXTRACT; }
    public Envelope<DocumentSourceWorkspace> process(Envelope<DocumentSourceWorkspace> input) {
        var source = input.payload();
        extractor.extract(source.text(), source.maximumMatchCharacters(), source);
        var decisions = source.decisions();
        if (!tracer.isEnabled() && decisions.size() == source.indicators().size()) {
            return input;
        }
        var collected = new BoundedDiagnosticCollector(diagnosticLimit, PipelineDiagnosticCodes.DIAGNOSTICS_SUPPRESSED);
        try (var cursor = decisions.open()) {
            while (cursor.next()) {
                var decision = cursor.value();
                ExtractionDecisionObserver.trace(decision, tracer);
                if (decision.status() == ExtractionDecisionStatus.DROPPED_OVERLAP) {
                    collected.add(ExtractionDecisionObserver.dropped(decision,
                            source.acceptedType(decision.span().start(), decision.span().end()).orElse(null), diagnostics));
                }
            }
        }
        return input.withDiagnostics(collected.batch());
    }
}
