# Control Flex × Spooky Doors

A compatibility bridge that puts **Spooky Doors on your controller** — grab a door with a held button and push or pull it with a stick or trigger, instead of wiggling the mouse.

---

## What This Does

Without this mod, a controller **cannot operate a Spooky Doors door**.

Spooky Doors exposes no API for "operate this door". It listens on the mouse pipeline (`MouseHandler.onPress` / `onMove`) and integrates the horizontal cursor displacement itself. It registers **no ControlFlex action** and no Minecraft key mapping — there is nothing for ControlFlex to bind to.

This bridge registers three native ControlFlex actions and replays the exact gesture a mouse player produces: press Use on the looked-at door, feed absolute cursor positions while the action is held, release when it ends. Spooky Doors keeps ownership of the door state, sound and server sync.

**The result:** look at a door, hold Grab, push or pull with the bound direction, release — the door moves exactly as it does under a mouse.

---

## Features

- 🚪 **Grab, push, pull** — three plain in-game actions, bound in ControlFlex like any other action.
- 🎮 **Analog where it matters** — a stick direction or trigger uses its deflection as speed: half push opens at half pace, letting go leaves the door where it stopped.
- 🔘 **Digital works too** — a face button or bumper with no travel steps 5% of the door's swing per tick while held (about a second end to end); a one-shot binding gives a single 15% nudge.
- 🔁 **Hinge-aware** — the bridge compensates the door's hinge so two doors differing only in hinge react the same way; the mod's own player-side rule is left intact, so pushing closes a door from behind.
- 🎯 **Only doors the mod would accept** — every condition of Spooky Doors' own grab check is mirrored before a press is injected: the `doors` / `excluded_doors` tags, door type, the `haunts_doors` / `exorcises_doors` items, and the per-door `spooky` flag.
- 🧩 **No fake keyboard input** — nothing is written into key state; the gesture goes through the same private mouse calls the door mod listens on.
- 🛡️ **Safe on a declined grab** — the press is released in the same tick and retried after a short cooldown, so vanilla Use never places a block or eats food.
- 🃏 **Shown on the Spooky Doors card** — a bundled compat config attributes the three ids to that mod in ControlFlex; it registers nothing and is purely cosmetic.
- 🧱 **Self-contained failure** — if Spooky Doors is absent or its state cannot be read, targeting switches itself off; ControlFlex core is untouched.
- 🧩 **One shared bridge** — the door logic, plugin and mixin are identical in both loaders' jars; only the entry point and metadata differ.

---

## Dependencies (Required)

Every Minecraft version is a separate JAR — pick the row that matches your game, then the JAR for your loader.

| Minecraft | Loaders | [ControlFlex](https://www.curseforge.com/minecraft/mc-mods/controlflex) | Spooky Doors |
|:---------:|:-------:|:------:|:------------:|
| 1.20.1 | Forge · Fabric | ≥ 0.9.1 | optional, 1.20+ line |
| 1.21.1 | Fabric · NeoForge | ≥ 0.9.1 | optional, 1.21+ line |
| 26.1.2 | Fabric · NeoForge | ≥ 0.9.1 | optional, 26.1 line |
| 26.2 | Fabric · NeoForge | ≥ 0.9.1 | optional, 26.2 line |
| 26.3 | Fabric · NeoForge | ≥ 0.9.1 | optional, 26.3 line |

ControlFlex **is** required: without it the three actions are never registered. Spooky Doors is declared optional, so the mod will load without it — but no door can ever be targeted, making the bridge inert.

ControlFlex must be at API **0.9.2.4+** and built at core `4058359b5` or later, which latches a registered action by the mode that actually fired. Older cores derive that mode from the registration instead, so an action you bind as HOLD reports active for a single tick and the drag ends immediately.

Java 17 (1.20.1), 21 (1.21.1) and 25 (26.x) respectively.

This is a **client-side** mod. Nothing needs to be installed on the server.

---

## The Actions

| Action | Id | Registration |
|---|---|---|
| Grab Door | `cfx_compat_spookydoors:grab` | plain in-game action |
| Push Door | `cfx_compat_spookydoors:push` | plain in-game action |
| Pull Door | `cfx_compat_spookydoors:pull` | plain in-game action |

They are **not** pseudo keys and not `KeyMapping`s: ControlFlex lists them in the normal binding screens next to every other in-game action, with no `groupModId`, so button conflicts stay visible in the global layer pages. The bundled compat config additionally lists the same three ids under the Spooky Doors card.

**All three ship unbound** — no default registration and no bindings in the compat config. Bind them yourself.

A suggested setup: pick a shift layer whose left stick is otherwise free (clear its `move_*` and `sprint` binds), then bind Grab → left stick click (HOLD), Push → stick forward (HOLD) and Pull → stick back (HOLD). Hold the layer button, look at a door, click, push or pull, release. ControlFlex has no per-button exclusivity, so the layer is what keeps the stick from doing two things at once.

---

## Compatibility

- ✅ Works in singleplayer and multiplayer — client-side only; the door mod handles the server side.
- ✅ Identical behaviour on both loaders in every row: Forge/Fabric on 1.20.1, Fabric/NeoForge from 1.21.1 onward.
- ✅ Analog and digital bindings can be mixed, e.g. a stick for Push and a face button for Pull.
- ✅ The mouse and keyboard keep working normally; nothing is rewritten on either side.
- 📌 **Use must be bound to a mouse button.** If it is bound to a keyboard key, there is no mouse button to simulate and the bridge will not grab.
- 📌 No screen may be open when you grab — drags are an in-game action only.
- 📌 The three actions live in the in-game layer; there are no per-screen bindings.

---

## How It Works

```
look at a door, hold Grab
            ↓
DoorTargeting mirrors Spooky Doors' own checks
            ↓
MouseHandler accessor injects one Use press
            ↓
Spooky Doors swallows it and starts its own drag state
            ↓
Push / Pull magnitude comes from the bound ControlFlex axis
            ↓
DragRate converts it to cursor displacement (hinge sign applied)
            ↓
MouseHandler accessor feeds absolute cursor positions
            ↓
Spooky Doors updates openness, sound and server sync
            ↓
release Grab → matching mouse release → drag ends
```

`onMove` takes **absolute** cursor coordinates, so the bridge keeps a virtual cursor seeded from the real one at grab time. The hinge flip is applied here because the bridge has no physical left/right to move; the player-side flip belongs to Spooky Doors and is deliberately left alone.

Everything runs through the `IControlFlexPlugin` SPI: the compat config is installed first, the actions are registered next, and the drag engine is enabled only once ControlFlex reports it is ready.

---

## Not Supported

- **Use on a keyboard key** — the bridge needs a mouse button to replay; see above.
- **Doors Spooky Doors declines** — excluded by tag, wrong door type, carrying a bypass item, or not marked `spooky`. A declined press falls through to vanilla Use, so it is never sent.
- **Grabbing from a GUI screen** — no drag is attempted while a screen is open.
- **Vertical door motion** — Spooky Doors integrates horizontal displacement only.
- **Per-screen bindings** — the actions are registered in the in-game layer only.
- **ControlFlex older than API 0.9.2.4** — the bridge starts but registers nothing and disables the drag engine, because analog magnitudes cannot be read.
- **ControlFlex cores without the mode-latch fix** — HOLD bindings end after one tick; update core instead of working around it here.
- **Rebinding Spooky Doors itself** — a ControlFlex binding decides which controller button fires an action; it does not touch the door mod's own settings.

---

## Notes

- This mod is **client-side only** — it neither needs nor changes anything on a server.
- If an action seems dead, check that Use is a mouse bind, no screen is open, the crosshair is on a door Spooky Doors considers `spooky`, and Grab is held.
- The compat config is installed to `config/controlflex/compat/mods/spookydoors.json`. Deleting it does not break the actions — they simply stop appearing on the Spooky Doors card.
- Install the JAR that matches both your Minecraft version and your loader (Forge / Fabric / NeoForge).
