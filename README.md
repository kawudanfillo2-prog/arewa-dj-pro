# Arewa DJ Pro
Native Android, landscape-first dual-deck DJ application.

The user-approved screenshot is the visual source of truth: black/charcoal studio surface, blue Deck A on the left, red Deck B on the right, central EQ/mixer, transport/performance controls, and music library along the bottom. Preserve layout, colors, relative sizing, and control positions as closely as practical across Android screen sizes.

## Status
Initial Android project scaffold and reference-matched interface. Audio features are implemented and tested in milestones; never represent a visual control as a working audio feature until wired to the engine and verified on hardware.

## Planned engine
Independent deck playback, BPM and beat-grid analysis, tempo matching, beat-phase alignment, drift correction, EQ, cue monitoring, loops, hot cues, effects, recording/export, and external controller support.

Sync is a pipeline (tempo estimate -> phase estimate -> align -> monitor drift), not merely copying one BPM number. Real latency depends on device and audio route.
