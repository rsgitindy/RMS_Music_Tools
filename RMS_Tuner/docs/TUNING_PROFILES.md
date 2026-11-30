# Tuning profiles in v0.4.0

The instrument selects a detection range. The tuning profile selects target frequencies. Automatic uses the three corresponding stretch presets for an upright, grand or concert grand. Universal, electronic keyboard, winds and brass use equal temperament in Automatic. A manual choice stays selected when the instrument changes.

All notes are sounding pitches. Targets use `ET × 2^(offset / 1200)`. Cents are `1200 × log2(measured / target)`. Chromatic detection finds the closest corrected target in cents. Focus searches within ±75 cents of the corrected target. The measured Hz readout is the rolling geometric average of the detected frequencies. Applying a profile leaves the input frequencies intact. Every profile anchors A4 to the configured frequency.

## Piano presets

These illustrative Railsback-style approximations are intended as starting curves. They model wider bass stretch for shorter scale lengths and similar treble curvature. Individual pianos and tuning methods vary. The grand treble is approximately 30–35 cents sharp at the top and the modeled grand bass is roughly 10–20 cents flat near the bottom, consistent with the scale of Rigaud et al. figures 7–10. The smaller and larger bass allowances are application choices informed by differences in piano scaling. They have not been fitted to specific upright or concert-grand instruments. Calibration against a particular piano requires its measured partials.

| MIDI key | 21 | 33 | 45 | 57 | 69 | 81 | 93 | 105 | 108 |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| Upright | −22 | −13 | −6 | −2 | 0 | 3 | 10 | 26 | 34 |
| Grand | −16 | −9 | −4 | −1.5 | 0 | 2.5 | 9 | 24 | 32 |
| Concert grand | −11 | −6 | −3 | −1 | 0 | 2 | 8 | 23 | 31 |

Offsets are in cents. Interpolation is linear by MIDI key, with constant offsets outside A0–C8. [Rigaud, David and Daudet, 2013](https://pubmed.ncbi.nlm.nih.gov/23654413/) [Jaatinen and Pätynen, 2022](https://doi.org/10.1121/10.0013572) [Giordano, 2015](https://doi.org/10.1121/1.4931439)

## Key and harmonic context

Just and Pythagorean use the selected tonal center and one fixed interval spelling for each pitch class. The octave repeats. The app does not infer a chord. Ratios from the tonic in ascending semitones are below. A common offset makes A4 equal to the reference while preserving interval ratios. [University of the Arts Helsinki, Basics of Acoustics](https://web.uniarts.fi/akustiikka/indexf21c.html?id=49&la=en)

| Profile | Ratios from tonic through major seventh |
| --- | --- |
| Five-limit just | 1/1, 16/15, 9/8, 6/5, 5/4, 4/3, 45/32, 3/2, 8/5, 5/3, 9/5, 15/8 |
| Pythagorean | 1/1, 256/243, 9/8, 32/27, 81/64, 4/3, 729/512, 3/2, 128/81, 27/16, 16/9, 243/128 |

Custom accepts twelve pitch-class offsets from −40 to +40 cents. The A offset is subtracted from every entry so A4 stays anchored. Horn harmonic partial maps fundamental × partial to its nearest equal-tempered note in that register. All other notes stay equal-tempered and A4 remains fixed even if the partial maps to A4. For example, partial seven of C2 is about 31.17 cents flat of B♭4. This is a mathematical harmonic-series reference. Real brass resonance, valve combination and embouchure can change the played pitch.
