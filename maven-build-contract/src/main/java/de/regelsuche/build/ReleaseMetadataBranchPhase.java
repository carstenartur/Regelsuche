package de.regelsuche.build;

import javax.inject.Named;
import javax.inject.Singleton;

/** A unique checkpoint preserves Apache's phase-based resume semantics. */
@Named("regelsuche-sync-branch-metadata")
@Singleton
public final class ReleaseMetadataBranchPhase extends ReleaseMetadataPhase { }
