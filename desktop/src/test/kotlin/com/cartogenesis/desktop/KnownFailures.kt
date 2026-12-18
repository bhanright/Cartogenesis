package com.cartogenesis.desktop

/**
 * The shared test support's known-failure helper and its violation, by this package's name, so that
 * this module's clauses and their imports read as they did: one implementation for every module,
 * held to its behavior by `:worldgen`'s `KnownFailuresTest` and `PinRecordsTest`.
 */
internal typealias KnownFailures = com.cartogenesis.worldgen.KnownFailures

/** A re-armed clause's own failure, with the signature that says which failure it is. */
internal typealias RecordedViolation = com.cartogenesis.worldgen.RecordedViolation
