package com.iocextractor.bootstrap;

import com.iocextractor.adapter.processing.camel.runtime.CamelRouteRuntime;
import com.iocextractor.adapter.out.sink.csv.CsvArtifactPreparer;
import com.iocextractor.application.artifact.RoutedArtifactCandidate;
import com.iocextractor.application.pipeline.payload.IndicatorOccurrence;
import com.iocextractor.application.port.out.artifact.DocumentProcessingPlan;
import com.iocextractor.application.port.out.artifact.DocumentProcessingSession;
import com.iocextractor.processing.session.IndicatorProcessingSession;
import com.iocextractor.application.port.out.artifact.ArtifactPreparer;
import com.iocextractor.platform.diagnostics.result.Result;
import com.iocextractor.platform.diagnostics.DiagnosticFactory;
import com.iocextractor.diagnostics.codes.ClassificationDiagnosticCodes;
import com.iocextractor.processing.classification.IndicatorClassifier;
import com.iocextractor.processing.model.ClassifiedIndicator;
import java.time.Clock;
import com.iocextractor.application.artifact.DocumentObservationSelection;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.HashSet;
import com.iocextractor.application.artifact.policy.ArtifactWritePolicy;

/** Binds attributed document occurrences to the shared IOC route adapter. */
final class DocumentProcessingAdapter implements DocumentProcessingPlan {
    private final IndicatorClassifier classifier;
    private final IocProcessingRouteAdapter route;
    private final Map<String, CsvArtifactPreparer> preparers;
    private final DocumentObservationSelection observationSelection;
    private final DiagnosticFactory diagnostics;
    private final Set<String> retainedOnlyBranches;

    DocumentProcessingAdapter(ProcessingPlanCatalog.CompiledPlan plan,
                              CamelRouteRuntime runtime, IndicatorClassifier classifier,
                              Clock clock) {
        this(plan, runtime, classifier, clock, List.of());
    }

    DocumentProcessingAdapter(ProcessingPlanCatalog.CompiledPlan plan,
                              CamelRouteRuntime runtime, IndicatorClassifier classifier,
                              Clock clock, List<ArtifactPreparer> preparers) {
        this(plan, runtime, classifier, clock, byArtifact(preparers));
    }

    DocumentProcessingAdapter(ProcessingPlanCatalog.CompiledPlan plan,
                              CamelRouteRuntime runtime, IndicatorClassifier classifier,
                              Clock clock, Map<String, CsvArtifactPreparer> preparers) {
        this.classifier = Objects.requireNonNull(classifier, "classifier");
        this.route = new IocProcessingRouteAdapter(plan, runtime, clock);
        this.preparers = Map.copyOf(preparers);
        var retainedOnly = new HashSet<String>();
        plan.bindings().forEach((branch, binding) -> {
            var preparer = preparers.get(binding.artifact());
            if (preparer != null && preparer.writePolicy().duplicateSelection()
                    == ArtifactWritePolicy.DuplicateSelection.KEEP_FIRST) {
                retainedOnly.add(branch);
            }
        });
        retainedOnlyBranches = Set.copyOf(retainedOnly);
        this.observationSelection = DocumentObservationSelection.valueOf(plan.observationSelection().name());
        this.diagnostics = new DiagnosticFactory(clock);
    }

    private static Map<String, CsvArtifactPreparer> byArtifact(List<ArtifactPreparer> preparers) {
        Map<String, CsvArtifactPreparer> result = new LinkedHashMap<>();
        for (ArtifactPreparer preparer : preparers) {
            result.put(preparer.name(), (CsvArtifactPreparer) preparer);
        }
        return result;
    }

    @Override
    public DocumentObservationSelection observationSelection() {
        return observationSelection;
    }

    @Override
    public Result<List<RoutedArtifactCandidate>> prepare(IndicatorOccurrence occurrence) {
        try (var session = new IndicatorProcessingSession(classifier, 0, 0)) {
            return prepare(occurrence, session);
        }
    }

    @Override
    public DocumentProcessingSession openSession() {
        var semantics = new IndicatorProcessingSession(classifier);
        return new DocumentProcessingSession() {
            @Override
            public Result<List<RoutedArtifactCandidate>> prepare(IndicatorOccurrence occurrence) {
                return DocumentProcessingAdapter.this.prepare(occurrence, semantics);
            }

            @Override
            public void close() {
                semantics.close();
            }
        };
    }

    private Result<List<RoutedArtifactCandidate>> prepare(IndicatorOccurrence occurrence,
                                                         IndicatorProcessingSession session) {
        if (!classifier.supports(occurrence.indicator())) {
            return Result.of(List.of(), List.of(diagnostics.create(
                    ClassificationDiagnosticCodes.UNSUPPORTED_INDICATOR_TYPE)
                    .with("type", occurrence.indicator().type()).with("classifier", classifier.name())
                    .with("indicator", occurrence.indicator().value()).build()));
        }
        var original = new ProcessingView(new ClassifiedIndicator(occurrence.indicator(),
                session.classify(occurrence.indicator())),
                occurrence.orderingPosition(), occurrence.tieOrdinal(), preparers, session,
                occurrence.retainedObservation());
        return route.prepare(original, occurrence.retainedObservation() ? Set.of() : retainedOnlyBranches);
    }
}
