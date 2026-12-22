package com.jesuslcorominas.teamflowmanager.data.remote.datasource

import com.jesuslcorominas.teamflowmanager.data.core.datasource.DynamicLinkDataSource

// ── Stub datasources for iOS Phase 2 MVP ─────────────────────────────────────
// Write operations and local-only operations throw NotImplementedError.
// Read operations return safe empty/null defaults so the app navigates normally
// when no data is present.

class NoOpDynamicLinkDataSource : DynamicLinkDataSource {
    override suspend fun generateTeamInvitationLink(
        teamId: String,
        teamName: String,
    ): String = throw NotImplementedError("generateTeamInvitationLink not implemented for iOS Phase 2")
}
