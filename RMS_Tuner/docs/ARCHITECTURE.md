# Architecture

## 0.4.0 preview architecture
PitchDetector owns the Stage spectral path and Normal YIN path. Tracking combines gate-qualified input, note confirmation, a short motion stream and the longer measured-frequency display response. It expires dated samples before testing jumps, rejects a lone large deviation, and accepts a coherent group. A 300 ms validity window tolerates detection gaps. Stage retains its harmonic scores, prior preference and ambiguity check. A distinct challenger may replace a prior after 160 ms of sustained dominance.
The corrected frequency model supplies the chromatic target, Focus limits and cents stream. See [tuning profiles](TUNING_PROFILES.md). Audio capture uses the existing microphone source fallback. Background learning is held for the Activity session.
Turntable uses native controls over a Canvas surface. The panel, branding, tonearm, blank vinyl, grooves, reflection, three ring paths, tracks, caps and readings are composited separately. A single Activity reflows the deck at size changes so rotation preserves audio and the current reading. The root uses the Android content area inside the system bars.

Native Kotlin Activity and Canvas, 48 kHz mono PCM, 4096 sample window, 1024 sample hop. YIN pitch estimate, adaptive noise floor or manual dBFS gate. Response averages log frequency over selected interval, resets on note change or silence; UI throttled separately from capture. Target rejects estimates outside ±75 cents. SharedPreferences store configuration; window keep-screen-on flag controls timeout. No audio storage or networking. Simulated strobe. Test lifecycle, CPU and accuracy on physical devices.

## 0.3.0 Stage engine
Normal uses legacy YIN; Stage uses 8192-sample Hann window, 16384-point FFT, interpolated peaks, harmonic scoring, tracked pitch preference and ambiguity rejection. YIN refines agreeing spectral estimates. Focus restricts candidate fundamentals to ±75 cents of selected concert note, not a physical microphone beam or source separator. Instrument profiles are approximate sounding ranges. Learn background averages 94 frames (~2 seconds), subtracts persistent spectral power; clear via mode menu. Background is session-only. Unprocessed microphone when supported, voice recognition then MIC fallback. Stage confirmation at least 150 ms. Default Stage. Test competing tones at −20/−10/−6/−3/0 dB, random noise, harmonic and octave errors, transitions, focus, background learning and actual stage use; benchmark CPU and battery. No measured stage performance yet.

## Historical v0.3.1 tracking proposal
In Response.add(), expire historical samples before outlier rejection; bound rejected candidate/history lifetime. Use logarithmic delta cents = 1200 * log2(newHz / oldHz), not fixed Hz thresholds: +25 cents is approximately +1.45% (0.80 Hz at 55 Hz, 6.40 Hz at 440 Hz). Evaluate trajectory, cents/second, continuity, confidence and harmonic evidence; accept coherent sustained changes while rejecting brief interference and octave errors. Inspect StageEngine tracking/ambiguity and gate/confirmation interactions for additional causes. Keep detection independent of display timing; preserve Focus capture range.

## Historical tuning target proposal
Separate detection profile from tuning target profile. Compute targetHz = equalTemperedHz * 2^(offsetCents/1200), where offsets may depend on note/register, tonal center, or explicitly selected harmonic partial. Calculate cents relative to corrected target, including Focus and strobe behavior; preserve measured Hz and A4 reference semantics. Avoid claiming universal piano stretch factors or horn corrections. Validate sourced preset curves, interpolation, reference anchoring, and harmonic context before release.

## Historical v0.4.0 handoff
The authorized development iteration at that time was v0.4.0. See V0.4.0_DEVELOPMENT_PLAN.md and V0.4.0_ACCEPTANCE_CRITERIA.md. These supersede earlier pending v0.3.1 and rotation-only layout decisions. User-approved portrait and landscape references take precedence. This records the original planning decision.

## Pending 0.4.3 architecture
Keep visual EMA state in the deck rendering layer, independent of detection and tracking. See [plan](V0.4.3_FADER_DAMPING.md).
