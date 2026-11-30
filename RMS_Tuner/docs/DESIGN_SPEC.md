# Design specification

## v0.4.0 preview layout
The implementation follows the approved [landscape](design/Approved_Landscape_Layout.png) and [portrait](design/Approved_Portrait_Layout.png) compositions. The board, branding and isolated tonearm are static art. Text, tracks, fader caps, platter rings and highlight are separate layers. Cents and intonation color use the short motion stream. The measured Hz display uses the configured averaging and refresh interval. The target and advanced controls are available through the hamburger menu, dedicated mode and A4 buttons, or input fader for sensitivity.

Classic high-contrast original tuner: black, large note, amber out of tune and green in tune, rectangular slider at bottom, dBFS meter and threshold at left. Fast 48 kHz capture independent of adjustable display averaging 25–1000 ms, default 250. Hold last reading indefinitely by default; freeze strobe on hold. Auto or manual sensitivity. Auto chromatic, lock current, or select concert note. Keep screen awake enabled by default, configurable and persistent. No network or ads. Performance targets require measurement; strobe is simulated.

## Historical v0.3.1 tracking requirement
Follow coherent pitch adjustments, gradual or abrupt, and vibrato while a note is sustained, without requiring silence. Reacquire valid sustained pitch within a bounded time. Separate note-name confirmation from within-note cents tracking and display refresh. Preserve Stage/Focus noise rejection and intentional last-reading hold during actual signal loss. Exact recovery targets to be established through testing.

## Superseded rotation-only display proposal
Use a circular main indicator with two or three concentric rows of turntable-style strobe marks. Maximize detected note size inside the circle; retain high contrast and green/amber tuning feedback. In horizontal mode rotate only the main indicator assembly 90 degrees to remain readable; do not reflow or reposition other controls relative to the portrait layout. Proposed optional realistic turntable theme (brushed metal, dark platter, illuminated marks) is a visual concept pending approval, not a requirement to add decorative controls. Proposed strobe direction: clockwise sharp, counterclockwise flat, stationary in tune; preserve hold behavior.

## Historical temperament and stretch proposal
Provide Automatic, None (12-tone equal temperament, no stretch), approximate upright/grand/concert grand piano stretch presets, just intonation, Pythagorean and custom offsets. Allow any profile regardless of instrument selection. Automatic maps Universal/no instrument and electronic keyboards to None, acoustic piano types to corresponding approximate stretch, winds/brass to equal temperament unless an explicit harmonic context is selected. Add keyboard/piano instrument choices as needed. Just intonation and Pythagorean require explicit tonal center and defined interval mapping; do not infer chord context. Horn harmonic-series offsets may be offered as an explicit contextual profile with selected fundamental and partial, not a universal horn stretch. Persist manual override across instrument changes; Automatic restores mapping. Show active profile and corrected target; retain raw measured Hz. Exact preset curves and defaults require validation before implementation.

## Historical v0.4.0 handoff
The authorized development iteration at that time was v0.4.0. See V0.4.0_DEVELOPMENT_PLAN.md and V0.4.0_ACCEPTANCE_CRITERIA.md. These supersede earlier pending v0.3.1 and rotation-only layout decisions. User-approved portrait and landscape references take precedence. This records the original planning decision.

## Pending 0.4.3
See [approved fader damping requirements](V0.4.3_FADER_DAMPING.md).
