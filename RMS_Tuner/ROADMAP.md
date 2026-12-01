# Roadmap
1. Validate core chromatic tuner on Samsung Android; tune latency, noise rejection and readability.
2. Validate strobe, low bass, octave stability and landscape.
3. Add target lock, sensitivity controls, transposition, pitch pipe, temperaments and presets without clutter.
4. Establish permanent signing and publish tested APK.

## Historical v0.3.1 proposal
Priority: correct sustained-note pitch tracking and bounded reacquisition without degrading Stage noise rejection. See docs/DEVELOPMENT_STATUS.md for defect and regression plan. Continue Android-only field testing; defer implementation until authorized.

- Pending v0.3.1 display redesign: circular strobe indicator and orientation-only rotation; evaluate optional realistic turntable theme separately before implementation.

- Pending v0.3.1: independent temperament/stretch tuning setting with automatic instrument defaults and manual override.

## Historical v0.4.0 handoff
The authorized development iteration at that time was v0.4.0. See docs/V0.4.0_DEVELOPMENT_PLAN.md and docs/V0.4.0_ACCEPTANCE_CRITERIA.md. These supersede earlier pending v0.3.1 and rotation-only layout decisions. User-approved portrait and landscape references take precedence. This records the original planning decision.

## 0.4.3 validation
Approved visual-only fader damping and persistent Off/Light/Normal/Heavy setting. See docs/V0.4.3_FADER_DAMPING.md. Implemented in source; build and device validation pending. SPL calibration sharing remains future work.
