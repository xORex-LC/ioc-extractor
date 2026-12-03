package com.iocextractor.bootstrap;

import com.iocextractor.platform.time.NtpConfiguration;
import com.iocextractor.platform.time.TimePolicy;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.UnknownHostException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;

/** Opt-in product policy for confirmed UTC. An empty endpoint list is offline holdover. */
public record TrustedTimeProperties(boolean enabled, Duration freshFor, Duration holdoverFor,
                                    Duration maximumUncertainty, Duration maximumCorrection,
                                    int driftPpm, int slewPpm, Ntp ntp) {

    TimePolicy policy() {
        requireComplete(freshFor, holdoverFor, maximumUncertainty, maximumCorrection);
        return new TimePolicy(freshFor, holdoverFor, maximumUncertainty, maximumCorrection, driftPpm, slewPpm);
    }

    Optional<NtpConfiguration> synchronization() {
        if (ntp == null) {
            return Optional.empty();
        }
        requireComplete(ntp.probeTimeout(), ntp.cycleTimeout(), ntp.refreshInterval(), ntp.maxBackoff(),
                ntp.maxSourceError());
        var peers = ntp.endpoints();
        if (peers.isEmpty() || peers.stream().anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException("NTP requires at least one configured endpoint");
        }
        return Optional.of(new NtpConfiguration(peers.stream().map(Endpoint::toEndpoint).toList(),
                Optional.ofNullable(ntp.resolver()).map(TrustedTimeProperties::resolver),
                ntp.quorum(), ntp.probeTimeout(), ntp.cycleTimeout(), ntp.refreshInterval(), ntp.maxBackoff(),
                ntp.maxSourceError()));
    }

    private static void requireComplete(Object... required) {
        if (Stream.of(required).anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException("Required Trusted Time configuration is missing");
        }
    }

    private static InetSocketAddress resolver(String configured) {
        boolean literal = configured.matches("[0-9.]+")
                || (configured.contains(":") && configured.matches("[0-9a-fA-F:.]+"));
        if (!literal) {
            throw new IllegalArgumentException("The Trusted Time DNS resolver must be a numeric address");
        }
        try {
            return new InetSocketAddress(InetAddress.getByName(configured), 53);
        } catch (UnknownHostException failure) {
            throw new IllegalArgumentException("Invalid Trusted Time DNS resolver address", failure);
        }
    }

    /** Explicit ordinary NTP policy for approved clocks and an optional numeric resolver. */
    public record Ntp(List<Endpoint> endpoints, String resolver, int quorum, Duration probeTimeout,
                      Duration cycleTimeout, Duration refreshInterval, Duration maxBackoff, Duration maxSourceError) {
        public Ntp {
            endpoints = endpoints == null ? List.of() : new ArrayList<>(endpoints);
        }

        @Override
        public List<Endpoint> endpoints() {
            return Collections.unmodifiableList(new ArrayList<>(endpoints));
        }
    }

    /** Identity and address of one approved NTP peer. */
    public record Endpoint(String host, int port, String sourceGroup) {
        NtpConfiguration.Endpoint toEndpoint() {
            requireComplete(host, sourceGroup);
            return new NtpConfiguration.Endpoint(host, port, sourceGroup);
        }
    }
}
