# Development instructions
Read README, docs/DESIGN_SPEC.md, docs/ARCHITECTURE.md and docs/DEVELOPMENT_STATUS.md before changes. Work only within RMS_Tuner and its dedicated workflow. Preserve unrelated root web app. Prioritize immediate startup, huge readable note, black background, green in tune, low latency and stable monophonic detection. No ads, network, analytics or recording storage. Keep package ID stable. Never commit signing keys. Update changelog and status with each change; distinguish measured results from targets. Run unit tests and build before claiming success; require physical phone tests before public release. Use feature branches and review changes. Original implementation only; do not copy proprietary branding or code.

Keep ROADMAP.md for planned work, docs/DEVELOPMENT_STATUS.md for field reports and defects, docs/DESIGN_SPEC.md for behavioral requirements, and docs/ARCHITECTURE.md for technical design. Mark proposals as pending; record completed changes in CHANGELOG.md only after implementation. Read ROADMAP.md before planning incremental releases. Android only until explicitly authorized otherwise.

## Historical v0.4.0 handoff
The authorized development iteration at that time was v0.4.0. See docs/V0.4.0_DEVELOPMENT_PLAN.md and docs/V0.4.0_ACCEPTANCE_CRITERIA.md. These supersede earlier pending v0.3.1 and rotation-only layout decisions. User-approved portrait and landscape references take precedence. This records the original planning decision.

## Current version policy
Use sequential numeric versions without dev/beta suffixes. Last validated 0.4.2; current source 0.4.3 in docs/V0.4.3_FADER_DAMPING.md. Track validation status separately. Explicit user-initiated WAV saving is permitted; no automatic recording storage.
