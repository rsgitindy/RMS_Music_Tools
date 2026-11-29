# Test plan
Run pitch and response unit tests. On phone and Fire tablet test 25/100/250/500/1000 ms response, sustained note stability, note changes, silence hold and resume, hold disabled, auto/manual gate in quiet/noise, dBFS meter, lock current and manual B-flat target rejection, settings persistence, screen timeout toggle, rotation, background/resume, permission denial, accuracy against reference and battery. Check debug signature compatibility before installing. Record measured results.

## 0.2.1
Automatic threshold bounded to −75 to −50 dBFS; strong unpitched sounds do not raise it. Pitch analyzed independently. Note stability defaults to 100 ms, adjustable 50–350 ms. Yellow threshold and reset in settings. Test sustained 440 Hz with household noise, isolated octave errors, real note changes, quiet recovery and manual threshold. Confidence and octave rejection are heuristic, not polyphonic separation. CI and device validation pending.
