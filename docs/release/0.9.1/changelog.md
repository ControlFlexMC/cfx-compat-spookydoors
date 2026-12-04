> [中文版](changelog.zh.md)

## 0.9.1 — First Release

Drive Spooky Doors with a controller — grab a door and push or pull it with a stick or trigger.

### Added

*   **Controller-driven doors** — Spooky Doors has no operation API and registers no ControlFlex action; the bridge registers three actions and replays the mouse gesture, leaving state, sound and sync to the door mod.
*   **Grab / Push / Pull** — plain in-game actions in ControlFlex's binding screens, shipped unbound.
*   **Analog and digital** — sticks and triggers use deflection as speed; held buttons step 5% of the swing per tick, one-shots 15%. Both can be mixed in one drag.
*   **Door mod's own rules** — every grab condition is mirrored (tags, type, items, `spooky` flag); a declined press is released at once, so vanilla Use never places a block.
*   **Hinge-aware** — the bridge applies the hinge flip; Spooky Doors keeps its player-side rule.
*   **Both loaders, one source** — Fabric and Forge/NeoForge, on 1.20.1, 1.21.1, 26.1.2, 26.2 and 26.3 (separate JARs).
*   **Card attribution** — a bundled compat config lists the actions on the Spooky Doors card; it registers nothing.

### Notes

*   Use must be bound to a mouse button; no screen may be open when grabbing.
*   Bind on a shift layer with a free left stick — see DESCRIPTION.md for a suggested setup.
*   Requires ControlFlex 0.9.1+ (API 0.9.2.4+, core `4058359b5`+); on 26.3, NeoForge 26.3.0.76+.
*   Spooky Doors is optional, but the bridge is inert without it. Client-side only.
