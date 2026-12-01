# Status — 2026-11-30

## 0.4.3 source
Implemented approved damping, typography and layout adjustments. CI and physical validation pending; last validated APK 0.4.2.

## Current version — 0.4.2
Verified [CI build](https://github.com/rsgitindy/RMS_Music_Tools/actions/runs/46450096089): compilation, unit tests and portrait/landscape smoke tests passed. User reports working well on phone; slider jerkiness is the next refinement. APK is a feature-branch test build, not a new public GitHub Release. Next planned version is 0.4.3; see [fader damping plan](V0.4.3_FADER_DAMPING.md).

## 0.4.1 field test
The first v0.4.0 phone test reported jumping readings with background noise alone. Automatic sensitivity now starts at −40 dBFS, adapts upward on unpitched background, and can be reset through Sensitivity. Manual sensitivity is unchanged. An explicit eight-second recording provides WAV samples for later analysis. Verify quiet instruments still clear the new gate and test recording and saving at the venue.

## 0.4.0 development preview
The approved layout references and provisional asset archive are committed. The preview implements independent tuning targets, continuous tracking and the reference-based portrait and landscape deck. The regression suite covers synthetic pitch steps, sweeps, vibrato, gate recovery, Stage competition, corrected targets and strobe motion. Physical device checks remain open for readability, clipping, touch targets, rotation, audio latency, Stage rejection, performance and battery. Formal release and merge await user approval after physical testing.

The unchanged v0.3.0 source and its 16 tests passed in [baseline CI](https://github.com/rsgitindy/RMS_Music_Tools/actions/runs/46345022890). The v0.4.0 suite added nine tests and passed all 25 in [preview CI](https://github.com/rsgitindy/RMS_Music_Tools/actions/runs/46347212795). Across 54 phase-continuous 72-cent step cases, the motion reading reached within 7 cents of the new pitch in 128–214 ms. At the 250 ms display setting, the measured-Hz readout reached that accuracy in 149–448 ms. The 1000 ms cases took up to 1941 ms on the measured-Hz readout. These are synthetic audio-time measurements.

0.1.0 user reported working. 0.2.0 source implements approved response, hold, sensitivity, concert pitch target, display and screen awake changes. Build and device tests pending. 48 kHz capture retained. Target mode rejects detected fundamentals outside ±75 cents; not a polyphonic selective detector. Automatic sensitivity uses a simple adaptive noise floor; test in ensemble noise. Strobe is simulated. Debug signing may differ between CI builds; permanent signing remains pending. Next validate CI, device responsiveness, hold, sensitivity, target and awake toggle. Main branch untouched.

## 0.2.1
Automatic threshold bounded to −75 to −50 dBFS; strong unpitched sounds do not raise it. Pitch analyzed independently. Note stability defaults to 100 ms, adjustable 50–350 ms. Yellow threshold and reset in settings. Test sustained 440 Hz with household noise, isolated octave errors, real note changes, quiet recovery and manual threshold. Confidence and octave rejection are heuristic, not polyphonic separation. CI and device validation pending.

## 0.3.0 Stage engine
Normal uses legacy YIN; Stage uses 8192-sample Hann window, 16384-point FFT, interpolated peaks, harmonic scoring, tracked pitch preference and ambiguity rejection. YIN refines agreeing spectral estimates. Focus restricts candidate fundamentals to ±75 cents of selected concert note, not a physical microphone beam or source separator. Instrument profiles are approximate sounding ranges. Learn background averages 94 frames (~2 seconds), subtracts persistent spectral power; clear via mode menu. Background is session-only. Unprocessed microphone when supported, voice recognition then MIC fallback. Stage confirmation at least 150 ms. Default Stage. Test competing tones at −20/−10/−6/−3/0 dB, random noise, harmonic and octave errors, transitions, focus, background learning and actual stage use; benchmark CPU and battery. No measured stage performance yet.

## v0.3.0 field report, 2026-11-29
User reports DaTuner follows a sustained note during tuning adjustments; RMS Tuner sometimes freezes or appears to lose detection until the note is stopped and restarted. Source inspection confirms Response.add() returns on >25-cent median deviation before expiring old samples, allowing indefinite stale-history rejection. Other contributing causes remain unverified. No correction implemented; v0.3.0 remains frozen during field testing.
Regression plan: phase-continuous sweeps and steps in both directions exceeding 25 cents, within-note and across semitone boundaries, vibrato, silence/reacquisition, and moving sustained notes with noise/competing instruments. Cover low/mid/high registers, Normal/Stage/Focus (within capture range), multiple averaging intervals. Assert bounded recovery and no indefinite freeze; compare noise rejection against v0.3.0 and validate on physical Android before release. See design and architecture documents for requirements and proposed approach.

## Superseded display feedback
User requests circular main indicator with 2–3 strobe rings, largest possible note, and landscape rotation of only the main indicator rather than reformatting controls. Optional realistic audio turntable theme requested as mockup for evaluation. No implementation yet. Test readability, clipping, touch targets and orientation transitions on physical Android; preserve existing controls and detection behavior.

## Historical temperament request
User requests standard keyboard/horn temperament and stretch options, instrument-based automatic defaults, None for no instrument, and unrestricted manual selection. No implementation yet. Test automatic mapping, manual override persistence, equal temperament baseline, octave-dependent stretch, contextual harmonic targets, A4 calibration and Focus/strobe consistency. Preset numerical values remain to be researched and validated.

## v0.4.0 handoff
The authorized next development iteration is v0.4.0. See V0.4.0_DEVELOPMENT_PLAN.md and V0.4.0_ACCEPTANCE_CRITERIA.md. These supersede earlier pending v0.3.1 and rotation-only layout decisions. User-approved portrait and landscape references take precedence. No implementation or release changes in this documentation commit.

## 0.4.2
Interface refinements: compact record and hamburger, sensitivity on input fader, centered platter assembly, categorized menu, retained A4/mode quick access. SPL integration deferred. CI passed and user reports working well. Fader damping is planned for 0.4.3; no formal public release authorization.
