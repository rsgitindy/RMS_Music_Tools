# User guide

## Current version: 0.4.2

## Recording and sensitivity (introduced in 0.4.1)
Automatic sensitivity starts at −40 dBFS and raises the gate in sustained, loud background. Use Sensitivity → Reset automatic sensitivity to return to −40 dBFS. Choose Manual and lower the threshold if a quiet instrument does not register.

Tap the red Record button and keep the tuner open for eight seconds. Tuning continues during recording. Enter a note such as the venue, instrument, or background conditions. Choose a folder to save the 48 kHz mono WAV or discard it. The full note is stored in the WAV comment, with a short version suggested in the filename.

## Turntable operation
The record places measured Hz above the note and signed cents below. The faders are read-only. The dBFS cap and segmented meter respond to digital input over −60 to 0 dBFS. The intonation cap stays within ±20 cents while the readout shows the actual difference. Sharp turns the rings clockwise, flat turns them counterclockwise, and they settle within tolerance. The hamburger opens Tuning, Pitch Detection, Display & Behavior, User Guide, Technical Reference and About RMS Tuner. A4 and detection mode remain dedicated controls; tap the input fader or asterisk for sensitivity. The small red circular button records diagnostic audio. [Tuning profiles](TUNING_PROFILES.md) explains the temperament and stretch options.

Install the development APK and grant microphone permission. Auto detects nearest note; tap Auto/Target to lock the last detected note or select a sounding concert pitch C1–B7. Locked mode rejects unrelated detected pitches outside ±75 cents. Settings: display response 25–1000 ms (250 default), automatic or manual sensitivity (dBFS), hold last reading, keep screen awake, A4 reference, tolerance and simulated strobe. Green means in tune; amber means flat or sharp. HOLD retains last reading during silence. Meter shows relative digital level, not acoustic SPL. Debug APK may require uninstalling previous debug version if signatures differ.

## 0.2.1
Automatic threshold bounded to −75 to −50 dBFS; strong unpitched sounds do not raise it. Pitch analyzed independently. Note stability defaults to 100 ms, adjustable 50–350 ms. Yellow threshold and reset in settings. Test sustained 440 Hz with household noise, isolated octave errors, real note changes, quiet recovery and manual threshold. Confidence and octave rejection are heuristic, not polyphonic separation. CI and device validation pending.

## 0.3.0 Stage engine
Normal uses legacy YIN; Stage uses 8192-sample Hann window, 16384-point FFT, interpolated peaks, harmonic scoring, tracked pitch preference and ambiguity rejection. YIN refines agreeing spectral estimates. Focus restricts candidate fundamentals to ±75 cents of selected concert note, not a physical microphone beam or source separator. Instrument profiles are approximate sounding ranges. Learn background averages 94 frames (~2 seconds), subtracts persistent spectral power; clear via mode menu. Background is session-only. Unprocessed microphone when supported, voice recognition then MIC fallback. Stage confirmation at least 150 ms. Default Stage. Test competing tones at −20/−10/−6/−3/0 dB, random noise, harmonic and octave errors, transitions, focus, background learning and actual stage use; benchmark CPU and battery. No measured stage performance yet.

## 0.4.3 changes
Fader Damping under Display & Behavior affects cap motion only. Off, Light, Normal (default), Heavy. Sharp and flat signs are superscripted. Portrait A4 and mode controls sit side by side. Build validation pending.
