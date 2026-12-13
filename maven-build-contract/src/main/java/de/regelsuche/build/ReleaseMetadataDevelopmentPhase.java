package de.regelsuche.build;

import javax.inject.Named;
import javax.inject.Singleton;

/** A unique checkpoint preserves Apache's phase-based resume semantics. */
@Named("regelsuche-sync-development-metadata")
@Singleton
public final class ReleaseMetadataDevelopmentPhase extends ReleaseMetadataPhase { }
