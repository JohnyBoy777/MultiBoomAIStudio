# Future connected providers (not yet implemented)

The local `RemoteGenerationProvider` interface is a contract, not an active integration.

An authenticated cloud backend is necessary for production-grade image, character-consistent video, and synchronized audio generation. Mobile apps must not embed privileged provider secrets in an APK. Prefer per-account OAuth or a secure backend issuing scoped tokens. Validate published provider endpoint support before writing adapters; do not assume consumer website access also grants API access.

For each job, persist `provider`, `projectId`, `sceneId`, `requestVersion`, `status`, `estimatedCost`, `confirmedByUser`, `remoteJobId`, `outputUri`, error and timestamps. Require explicit confirmation before paid generation. Use WorkManager for durable local jobs, and a server queue if rendering cannot safely run on Android.

For YouTube, use Google OAuth 2.0 and `videos.insert` only after a user preview/approval. Include title, description, relevant audience setting (`status.selfDeclaredMadeForKids` when needed), privacy setting, category, playlist permissions and resumable upload. API app verification/review may be necessary. Do not promise monetization.
