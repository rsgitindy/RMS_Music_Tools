# Test plan

## v0.4.0 preview
Run the existing tests and the tracking, tuning and strobe regressions. The tracking suite passes phase-continuous 48 kHz windows through the same detector, gate and tracker used by the activity. It logs modeled input-to-motion and input-to-display response for sustained steps. Device latency also includes input buffering, scheduling and display presentation. Use the [v0.4.0 acceptance checklist](V0.4.0_ACCEPTANCE_CRITERIA.md) for the remaining installation, rotation, visual, acoustic and battery evaluation.

Run pitch and response unit tests. On phone and Fire tablet test 25/100/250/500/1000 ms response, sustained note stability, note changes, silence hold and resume, hold disabled, auto/manual gate in quiet/noise, dBFS meter, lock current and manual B-flat target rejection, settings persistence, screen timeout toggle, rotation, background/resume, permission denial, accuracy against reference and battery. Check debug signature compatibility before installing. Record measured results.

## 0.2.1
Automatic threshold bounded to −75 to −50 dBFS; strong unpitched sounds do not raise it. Pitch analyzed independently. Note stability defaults to 100 ms, adjustable 50–350 ms. Yellow threshold and reset in settings. Test sustained 440 Hz with household noise, isolated octave errors, real note changes, quiet recovery and manual threshold. Confidence and octave rejection are heuristic, not polyphonic separation. CI and device validation pending.

## 0.3.0 Stage engine
Normal uses legacy YIN; Stage uses 8192-sample Hann window, 16384-point FFT, interpolated peaks, harmonic scoring, tracked pitch preference and ambiguity rejection. YIN refines agreeing spectral estimates. Focus restricts candidate fundamentals to ±75 cents of selected concert note, not a physical microphone beam or source separator. Instrument profiles are approximate sounding ranges. Learn background averages 94 frames (~2 seconds), subtracts persistent spectral power; clear via mode menu. Background is session-only. Unprocessed microphone when supported, voice recognition then MIC fallback. Stage confirmation at least 150 ms. Default Stage. Test competing tones at −20/−10/−6/−3/0 dB, random noise, harmonic and octave errors, transitions, focus, background learning and actual stage use; benchmark CPU and battery. No measured stage performance yet.
