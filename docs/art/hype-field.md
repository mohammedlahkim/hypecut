# Target Sweep — the HYPECUT background

A control room watching a crowd. Each small square is one voice in the chat, drifting slowly on a shared current. A scan line sweeps the screen from top to bottom every nine seconds. Every target it crosses lights acid green, then fades over a few seconds, the way a radar remembers what it just saw.

The pointer is the operator's crosshair. It draws faint guide lines and its own coordinates, brackets every target within reach in steel, and locks the closest one in alert orange with a line back to the cursor.

Rules:
- One action colour (acid green #b4ff1f), alerts in orange #ff7a1a and red #ff3d33, everything else steel on graphite. No glow, ever.
- 30 frames per second at most; the loop stops in hidden tabs and under reduced motion, which gets one still frame.
- Seeded randomness (mulberry32): the same seed draws the same field.

Code: `frontend/src/app/shared/fx/scan-field.ts`, built on `core/fx/particles.ts`, `frame-gate.ts` and `random.ts`.
