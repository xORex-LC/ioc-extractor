package com.iocextractor.application.artifact;

import com.iocextractor.application.port.out.artifact.ArtifactIdentityResolver;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CanonicalArtifactIdentityResolverTest {

    @Test
    void row_key_is_sha256_of_canonical_json_array() {
        var resolver = new CanonicalArtifactIdentityResolver(List.of(
                new ArtifactIdentityDefinition("masks", List.of("mask"), false, 1)));

        assertThat(resolver.keyOf("masks", row("mask", " example.com ")))
                .get()
                .extracting(ArtifactRowKey::value)
                .isEqualTo(ArtifactIdentityDefinition.sha256("[\"example.com\"]"));
    }

    @Test
    void composite_identity_keeps_explicit_nulls() {
        var resolver = new CanonicalArtifactIdentityResolver(List.of(
                new ArtifactIdentityDefinition("addresses", List.of("forbidden_url", "forbidden_ip"), false, 1)));

        assertThat(resolver.keyOf("addresses", row("forbidden_url", "NULL", "forbidden_ip", "10.0.0.1")))
                .get()
                .extracting(ArtifactRowKey::value)
                .isEqualTo(ArtifactIdentityDefinition.sha256("[null,\"10.0.0.1\"]"));
        assertThat(resolver.preparationKeyOf("addresses", row("forbidden_url", "NULL", "forbidden_ip", "10.0.0.1")))
                .contains("16:addresses-row-v1[null,\"10.0.0.1\"]");
    }

    @Test
    void first_non_empty_identity_includes_selected_column() {
        var resolver = new CanonicalArtifactIdentityResolver(List.of(
                new ArtifactIdentityDefinition("hashes", List.of("hash_md5", "hash_sha1", "hash_sha256"), true, 1)));

        assertThat(resolver.keyOf("hashes", row(
                        "hash_md5", "NULL",
                        "hash_sha1", "ABC",
                        "hash_sha256", "NULL")))
                .get()
                .extracting(ArtifactRowKey::value)
                .isEqualTo(ArtifactIdentityDefinition.sha256("[\"hash_sha1\",\"ABC\"]"));
        assertThat(resolver.preparationKeyOf("hashes", row("hash_sha1", "ABC")))
                .contains("13:hashes-row-v1[\"hash_sha1\",\"ABC\"]");
    }

    @Test
    void all_null_identity_is_unresolvable() {
        var resolver = new CanonicalArtifactIdentityResolver(List.of(
                new ArtifactIdentityDefinition("masks", List.of("mask"), false, 1)));

        assertThat(resolver.keyOf("masks", row("mask", "NULL"))).isEmpty();
        assertThat(resolver.preparationKeyOf("masks", row("mask", "NULL"))).isEmpty();
        assertThat(resolver.preparationKeyOf("missing", row("mask", "example.com"))).isEmpty();
    }

    @Test
    void preparation_key_rejects_null_parts() {
        assertThatThrownBy(() -> ArtifactIdentityResolver.preparationKey("hashes-row-v1", null))
                .isInstanceOf(NullPointerException.class).hasMessage("canonical");
        assertThatThrownBy(() -> ArtifactIdentityResolver.preparationKey(null, "[]"))
                .isInstanceOf(NullPointerException.class).hasMessage("definitionId");
    }

    @Test
    void identity_hash_changes_when_epoch_independent_formula_changes() {
        var single = new ArtifactIdentityDefinition("masks", List.of("mask"), false, 1);
        var composite = new ArtifactIdentityDefinition("masks", List.of("mask", "source"), false, 1);

        assertThat(single.identityHash()).isNotEqualTo(composite.identityHash());
    }

    @Test
    void row_identity_is_independent_of_input_map_iteration_order() {
        var resolver = new CanonicalArtifactIdentityResolver(List.of(
                new ArtifactIdentityDefinition("masks", List.of("mask", "source"), false, 1)));
        ArtifactRow first = row("mask", "example.test", "source", "feed-a");
        ArtifactRow reversed = row("source", "feed-a", "mask", "example.test");

        assertThat(resolver.keyOf("masks", first))
                .isEqualTo(resolver.keyOf("masks", reversed));
    }

    @Test
    void canonical_json_escaping_is_stable_for_every_control_character() {
        assertThat(CanonicalArtifactIdentityResolver.jsonString(
                "quote=\" slash=\\ back=\b form=\f line=\n return=\r tab=\t low=\u0001"))
                .isEqualTo("\"quote=\\\" slash=\\\\ back=\\b form=\\f line=\\n "
                        + "return=\\r tab=\\t low=\\u0001\"");
    }

    @Test
    void identity_catalog_rejects_ambiguous_or_missing_definitions() {
        ArtifactIdentityDefinition masks = new ArtifactIdentityDefinition(
                "masks", List.of("mask"), false, 1);

        assertThatThrownBy(() -> new CanonicalArtifactIdentityResolver(null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("definitions");
        assertThatThrownBy(() -> new CanonicalArtifactIdentityResolver(
                java.util.Arrays.asList(masks, null)))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("definitions element");
        assertThatThrownBy(() -> new CanonicalArtifactIdentityResolver(List.of(masks, masks)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Duplicate artifact");
    }

    private static ArtifactRow row(String... pairs) {
        var values = new java.util.LinkedHashMap<String, String>();
        for (int i = 0; i < pairs.length; i += 2) {
            values.put(pairs[i], pairs[i + 1]);
        }
        return new ArtifactRow(Map.copyOf(values));
    }
}
