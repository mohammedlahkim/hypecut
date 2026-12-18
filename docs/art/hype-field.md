# Crowd Resonance — the algorithmic philosophy behind HYPECUT's look

Made with the `algorithmic-art` method: a written concept first, then code that expresses it.

A live chat is a crowd you cannot see. Thousands of strangers, each a single point of attention, drift
through the dark at their own pace. Crowd Resonance makes that crowd visible: every particle is one
voice, and the field they move through is the stream's mood. Nothing is drawn by hand. The picture is
what the algorithm leaves behind as it runs, a meticulously tuned system where every force and every
fade was balanced through careful iteration.

At rest the field is calm. Particles follow a slow flow of layered sines, a current with no
beginning and no end. Seeded randomness places each voice, so the arena looks the same each time you
return to it, yet no two regions are alike. Brightness lives in the particle itself: some voices are
faint and far, a few burn close. Lines appear only between neighbours near enough to hear each
other, a thin violet web that forms and dissolves without anyone deciding where.

The viewer is part of the crowd. The pointer is a presence the particles feel: they part around it,
then close back in as their velocity fades, the way a crowd makes room and fills the gap. Scrolling
moves time forward, so the light of the arena shifts from violet toward cyan and acid lime as the
story of a stream unfolds down the page.

Hype is resonance. When the crowd's pace climbs past its own normal, the field answers with pulses:
rings of energy that expand from the moment and fade. The waveform on the stream page is the same
idea at a different scale, its amplitude the hype score itself, so the art always tells the truth
about the chat. A highlight is the peak of resonance, the one moment the field flashes acid lime.

The quiet reference is the detector's own rhythm, hidden in the parameters. The waveform keeps a
five-second beat, the size of one chat window. Pulses settle in about thirty seconds, the cooldown
between highlights. The waveform never exceeds four times its idle swing, the ratio where the score
reaches one hundred. Someone who knows how HYPECUT measures a crowd will feel it. Everyone else sees
a calm field that comes alive.

## Parameters (the 10% that is tuned, the 90% is the algorithm)
- seed: fixed per surface, so every visit looks the same
- density: particles per 100x100 px (homepage 1, dashboard 0.35), capped at 400
- link distance: 90 px, link alpha fades with distance
- pointer radius: 120 px, push 0.9, damping 0.96 per frame
- palette: violet `#9b5cff`, cyan `#22e1ff`, acid lime `#c6ff3d` on `#07050d`
- motion stops when the tab is hidden or the visitor prefers reduced motion
