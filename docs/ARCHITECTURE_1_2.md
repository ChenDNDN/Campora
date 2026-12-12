# Campus Assistant 1.2 architecture foundation (1.2.0)

## Design boundary
Maintain Kotlin + Compose, the classic and Liquid Glass tab bars, the four independent tab stacks, the existing school authentication and official network clients. This phase changes capability, state, data projection, and routing contracts. It does not claim new TUST, teaching-cloud assignments, marketplace, weather or real-time campus endpoints, or introduce cloud synchronization.

## State and adapters
- SchoolProviders: school descriptor, supported service kinds and approved-to-display existing portal URLs. BUPT supports existing read-only academic integration and offline/reference/public services. TUST supports existing identity authentication and school/campus preferences only. Guest exposes no school-specific businesses.
- CampusViewModel.businessContext: loading state, provider, school, campus, matching school identity, separately recorded school session label, scoped mobile academic state and independent QQ account state. QQ login grants no school data access. A recorded identity is distinct from live SSO.
- CampusBusinessPolicy: all visible service groups, route gates, recovery destinations and scoped data projection. All business routes, including restored ones, check access; external catalog URLs check the same gate.
- CampusNavigationPolicy: ordinary page pushes preserve their actual caller; a successful initial authentication preserves that caller; switching school/identity or entering/leaving explicit archive mode resets business details. Deselecting school exits management and returns Home. Scroll scopes change with context.

## Data boundary
- Online data consists exclusively of the verified current BUPT account's mobile results, with classroom snapshots restricted to the selected campus. It never uses a fallback legacy record. Other schools and guest receive an empty school data projection. Current release still stores mobile results only in memory.
- Legacy backup import/export remains available, byte/schema validation and existing original-file preservation retained. A separate explicit local viewing mode is available via More for BUPT, after user confirms ownership; legacy format has no trusted full owner ID. No mixing with online records, no online term refresh in archive pages, visible labels, no persistent grant, closes on school/account/backup change and on process restart. Removed legacy tasks/materials/reservations remain only in the original backup, not visible through the app. Posts and weather are legacy read-only, not live services.
- Existing encrypted credential stores are unchanged. Mobile repository awaits cancellation of prior account job before restoring new account state. No new network access or saved credentials introduced. The privacy policy documents the change.

## Next phases
1. Compile/lint/test and device acceptance, including real account switch and app restoration; review school-approved integration permissions.
2. Introduce typed domain records + Room database with account/school/term isolation, transactional encrypted-at-rest design and explicit retention/deletion; no implicit legacy migration.
3. Independent synchronization scheduler with per-resource freshness, deduplication, expiry/recovery and bounded retry; keep existing 10-minute foreground refresh until replacement is tested.
4. Provider-specific clients for TUST only once documented and authorized; add campus-specific data and genuine functionality. No simulated results.

## 1.2.0 acceptance
- New CampusBusinessTest checks guest/loading, QQ independence, TUST capabilities, wrong account, explicit archive, route guards and navigation reset policy.
- PersonalManagementNavigationTest from prior draft verifies deselecting school returns Home. Fixed signature and CI configuration unchanged. CI and real-device acceptance remain pending.
