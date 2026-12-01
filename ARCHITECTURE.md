# TheChessPeaDoor — Architecture & Team Contract

Horror mod for **Minecraft Java 1.21.11**, **Fabric Loader 0.20.1**, **Fabric API 0.141.6+1.21.11**,
**Fabric Loom 1.14.10**, **Gradle 9.2.1 (wrapper)**, **Java 21**, **official Mojang mappings**.

This file is the single source of truth agreed between the lead, the **Code Agent** and the
**Texture Agent**. If you need to change something in a *contract* section, write it down in
your final report so the lead can reconcile it — never silently rename a contract symbol.

---------------------------------------------------------------------------------------------------

## 1. Ownership (who may edit what)

| Area | Owner | Paths |
|---|---|---|
| Build, metadata, this doc, README, audio | Lead | `build.gradle`, `settings.gradle`, `gradle.properties`, `gradle/`, `fabric.mod.json`, `ARCHITECTURE.md`, `README.md`, `assets/thechesspeadoor/sounds.json`, `assets/thechesspeadoor/sounds/**`, `tools/audio/**` |
| Contract stubs (shared, extend-only) | Lead → Code Agent fills bodies | `registry/*`, `entity/ChessMonsterEntity`, `entity/MonsterPhase`, `entity/piece/*`, `client/ClientHorrorState` |
| Server/common gameplay | **Code Agent** | `src/main/java/com/thechesspeadoor/**`, `src/main/resources/thechesspeadoor.mixins.json`, `src/main/resources/data/**`, `assets/thechesspeadoor/lang/**`, `src/test/**`, `tools/` except `tools/textures` & `tools/audio` |
| Client gameplay (non-visual) | **Code Agent** | `src/client/java/com/thechesspeadoor/client/network/**`, `client/screen/**`, `client/sound/**`, `client/TheChessPeaDoorClient.java`, `src/client/resources/thechesspeadoor.client.mixins.json` |
| Models, renderers, textures, VFX | **Texture Agent** | `src/client/java/com/thechesspeadoor/client/render/**` (models, render states, renderers, layers, particles, HUD overlay), `assets/thechesspeadoor/textures/**`, `assets/thechesspeadoor/models/**`, `assets/thechesspeadoor/items/**`, `assets/thechesspeadoor/particles/**`, `assets/thechesspeadoor/icon.png`, `tools/textures/**` |

Rules:
* **Contract symbols** (marked "CONTRACT" / "RENDER CONTRACT" in Javadoc) may be *extended* but not
  renamed, removed or re-typed. Enum constants may not be reordered (ordinals are synced/saved).
* The Code side never edits `client/render/**`; the Texture side never edits anything outside its paths.
* `ClientHorrorState` fields: Code side writes them, Texture side reads them (and advances `intensity`).

## 2. Toolchain notes for 1.21.11 (Mojang names) — read before writing code

* Decompiled sources (grep them, they are the ground truth):
  `/tmp/claude-0/-home-user-TheChessPeaDoor/2d9d1762-a76b-5fcf-a145-62e9f3ba776d/scratchpad/mcsrc` (Minecraft common+client)
  and `.../scratchpad/fabricsrc` (Fabric API). Javap helper: `.../scratchpad/jp.sh <fqcn> [grep]`.
  Vanilla assets: `~/.gradle/caches/fabric-loom/1.21.11/minecraft-client.jar` (`unzip -l`/`unzip -p`).
* `ResourceLocation` is now **`net.minecraft.resources.Identifier`** (`Identifier.fromNamespaceAndPath`,
  `Identifier.withDefaultNamespace`). Helper: `TheChessPeaDoor.id("path")`.
* Entities: `hurtServer(ServerLevel, DamageSource, float)`, `doHurtTarget(ServerLevel, Entity)`,
  `defineSynchedData(SynchedEntityData.Builder)`, save/load via `addAdditionalSaveData(ValueOutput)` /
  `readAdditionalSaveData(ValueInput)`. `level()` returns `Level`; check `instanceof ServerLevel`.
* Entity types: `EntityType.Builder.of(...).sized(w,h).build(ResourceKey)`; items need
  `new Item.Properties().setId(key)`; spawn eggs: `new SpawnEggItem(props.spawnEgg(type))`.
* Rendering is the **submit/render-state** pipeline: `EntityRenderer#createRenderState`,
  `extractRenderState(T, S, float)`, `submit(S, PoseStack, SubmitNodeCollector, CameraRenderState)`.
  Models: `EntityModel<S>` + `setupAnim(S)`; `LayerDefinition`/`MeshDefinition`/`CubeListBuilder`.
  Render types: `net.minecraft.client.renderer.rendertype.RenderTypes` (e.g. `RenderTypes.eyes(id)`).
  Good vanilla templates: `CreakingRenderer`/`CreakingModel` (tall thin mob + emissive eyes via
  `LivingEntityEmissiveLayer`), `EndermanModel`, `EyesLayer`.
* Fabric client registration: `EntityRendererRegistry.register(type, Ctx -> renderer)`,
  `EntityModelLayerRegistry.registerModelLayer(ModelLayerLocation, provider)`,
  `ParticleFactoryRegistry`, `HudElementRegistry`. Networking: `PayloadTypeRegistry.playS2C()/playC2S()`,
  `ServerPlayNetworking`, `ClientPlayNetworking`, payloads are `CustomPacketPayload` records with a `StreamCodec`.
* GUI: `GuiGraphics#blit(RenderPipelines.GUI_TEXTURED, Identifier, x, y, u, v, w, h, regionW, regionH, texW, texH)`.
* **Mob ground speed rule of thumb**: blocks/second ≈ 44 × (MOVEMENT_SPEED × speedModifier)².
  Sprinting player ≈ 5.6 b/s, zombie (0.23) ≈ 2.3 b/s. 6 b/s → 0.37, 9 b/s → 0.45, 12 b/s → 0.52.
  For exact speeds (bishop dash) set `setDeltaMovement` every tick instead of using navigation.

## 3. Registry IDs (namespace `thechesspeadoor`) — CONTRACT

### Entities (`registry/ModEntities`)
| id | class | hitbox w×h | notes |
|---|---|---|---|
| `chess_monster` | `entity.ChessMonsterEntity` | 0.6 × 1.9 (model 3 blocks) | thin humanoid, very long arms; small hitbox so it squeezes through 1×2 doorways, renderer hunches it under low ceilings |
| `pawn` | `entity.piece.PawnEntity` | 0.7 × 1.2 | |
| `knight` | `entity.piece.KnightEntity` | 0.8 × 1.8 | |
| `bishop` | `entity.piece.BishopEntity` | **1.0 × 2.0** | ambusher, 10 b/s dash |
| `rook` | `entity.piece.RookEntity` | 1.0 × 2.2 | |
| `queen` | `entity.piece.QueenEntity` | 0.9 × 2.6 | |
| `king` | `entity.piece.KingEntity` | 1.0 × 3.0 | |

Models must visually match the hitbox (1 block = 16 model px; model feet at y=24 in model space).

### Items: `<entity>_spawn_egg` for all 7 entities + creative tab `thechesspeadoor:main`.

### Sounds (`registry/ModSounds`, ids = `sounds.json` keys)
`monster.ambient`, `monster.hurt`, `monster.death`, `monster.scream`, `monster.count`, `monster.check`,
`monster.emerge`, `monster.flee`, `monster.sting`, `music.kocmoc`, `chess.move`, `chess.capture`,
`chess.check`, `piece.step`, `piece.hit`, `piece.break`, `piece.windup`, `piece.dash`, `piece.leap`,
`piece.charge`, `piece.promote`. Subtitle keys: `subtitles.thechesspeadoor.<id>` (Code side writes lang).

### Particles (`registry/ModParticles`): `chess_shard`, `void_mote` (SimpleParticleType).

## 4. Render contract (entity → renderer)

`ChessMonsterEntity`: `getPhase()` → `MonsterPhase`, `getPhaseTicks()`, `getEmergeProgress(partial)`,
`getCountdown()`. Constants `EMERGE_DURATION_TICKS = 60`, `SCREAM_DURATION_TICKS = 60`.
* During `EMERGING` the **server keeps the entity at its final standing position (AI frozen)**; the
  **renderer** produces the "rising through the floor" effect by offsetting the model down by
  `(1 - emergeProgress) * 3.2` blocks (e.g. via `getRenderOffset`) and the server spawns block-crack
  particles. During `DEFEATED` (lasts 60 ticks) the renderer sinks/shrinks/dissolves the model.
* Phase look & feel (procedural animation in `setupAnim`, see `MonsterPhase` Javadoc):
  IDLE sway · WATCHING motionless, head tilted, peeking · FLEEING long fast strides · OFFERING one arm
  extended palm-up · PLAYING crouched, hands hovering · COUNTING head twitch per count ·
  HUNTING sprint, arms dragging · STALKING slow sway/dance · FRENZY frantic flailing sprint ·
  SCREAMING head back, arms spread, jaw open, trembling · BRILLIANT fastest sprint, body leaned forward ·
  EMERGING arms reaching up · COMMANDING arms raised · DEFEATED collapse.

`AbstractChessPieceEntity`: `getKind()` → `PieceKind`, `getAction()` → `PieceAction`, `getActionTicks()`.
Actions (see `PieceAction` Javadoc): IDLE, WALK (hop/glide), WINDUP (shiver/lean back), DASH (lean
forward, motion blur-ish stretch), LEAP (knight arc), STUNNED (tumble/wobble), HIDE (pressed flat),
PEEK (lean sideways out), COMMAND (king raises crown, eyes flare), PROMOTE (pawn spin + glow).
Vanilla `attackTime`/`walkAnimationPos`/`walkAnimationSpeed` on `LivingEntityRenderState` are also available.

## 5. Asset contract (Texture side produces, Code side references)

All under `src/main/resources/assets/thechesspeadoor/`:
* `textures/entity/chess_monster/chess_monster.png` (+ `chess_monster_eyes.png` emissive).
* `textures/entity/piece/{pawn,knight,bishop,rook,queen,king}.png` (+ `*_eyes.png` emissive).
* `textures/item/<entity>_spawn_egg.png` (16×16) + `models/item/<entity>_spawn_egg.json` +
  `items/<entity>_spawn_egg.json` (1.21.4+ item definitions).
* **Chess GUI** (used by the Code side's `ChessScreen`):
  * `textures/gui/chess/board.png` — **256×256** file. Board with frame occupies (0,0)–(208,208):
    8 px frame, then 8×8 squares of **24×24 px**; square (col c, row r) top-left = (8+24c, 8+24r),
    row 0 = rank 8 when viewed by White; (0,0) square **light** (a8 is light). No coordinate letters
    baked in (board may be flipped 180°, which preserves colours).
  * `textures/gui/chess/pieces.png` — **192×64** file, 6 columns × 2 rows of **32×32** sprites,
    transparent background. Row 0 = white pieces, row 1 = black pieces. Columns:
    0 King, 1 Queen, 2 Rook, 3 Bishop, 4 Knight, 5 Pawn.
* **HUD overlay** (Texture side implements it, reading `ClientHorrorState`):
  `textures/gui/overlay/vignette.png` (256×256, RGBA), `textures/gui/overlay/static.png` (128×128 noise).
* Particles: `particles/chess_shard.json`, `particles/void_mote.json` + `textures/particle/*.png`.
* Mod icon: `assets/thechesspeadoor/icon.png` (128×128).

Art direction: **dark, uncanny, readable at night**. The Chess Monster: emaciated ash-grey/charcoal
skin, faded black-and-ivory checkerboard patches across the torso like a skin pattern, extremely long
arms reaching below the knees with long clawed fingers, small head with a pale porcelain face, hollow
eye sockets with **glowing eyes (emissive)**, a too-wide crooked grin, a small crown-like ridge on top.
Living chess pieces: **black lacquered ebony** with ivory/brass inlay and cracks, each with glowing
emissive eyes (red/violet), faithful silhouettes (pawn ball head, knight horse head, bishop mitre with
diagonal slit, rook crenellations, queen spiked crown, king cross). Pieces have no legs — they hop/glide.

## 6. Gameplay specification (Code side implements)

### Per-player progression
Stored with a persistent Fabric data attachment on the player (`copyOnDeath`): `stage` 1..5
(6 = completed / peace), the day index of the last handled night, flags. Each in-game night
(overworld, `dayTime % 24000` ≥ 13000) the night director schedules the player's stage event
30–90 s after dusk. **Survive until dawn → stage + 1. Caught (died) → the same night repeats.**
Night 2 won/drawn chess counts as survived. At dawn all event entities vanish (void_mote particles).
Chess Monster is not meant to be killed: 300 HP, armor; below 25 % HP it flees and vanishes (counts as
survived). Immune to fire, fall, drowning and in-wall damage. Event entities are not saved to disk.
Because it is **3 blocks tall it cannot pass 2-block-high doorways** — hiding in a house is the
counter-play for nights 2–4, which night 5 punishes (it comes up through the floor).

### Night 1 — the watcher
Spawns 28–45 blocks away beside a tree trunk (behind it relative to the player, half peeking); phase
WATCHING; motionless, head follows player. Flees (FLEEING, ~9 b/s, then vanishes) when the player comes
within 16 blocks, stares at it (look·dir > 0.97) for 3 s, or after 90 s. 2–3 sightings per night.

### Night 2 — the game
Spawns 6–10 blocks away outside the player's view (sting sound), phase OFFERING, chat
`<The Chess Monster> Сыграем?` with clickable **[Принять] [Отказаться]**; right-clicking the monster also
accepts. Decline / attack / ignore 60 s → treated as a loss. Accept → phase PLAYING, chess GUI opens.
Engine strength target **≈3200 Elo** (see §7). While the game is active **no other mob may target or
damage the player** (mixin on `Mob#setTarget` + `ServerLivingEntityEvents.ALLOW_DAMAGE`, clear targets
of nearby mobs). Closing the screen keeps the game; right-click the monster to reopen; walking > 12 blocks
away = forfeit. Results:
* **Loss** (mate / resign / forfeit / decline): phase COUNTING, chat `1...`, `2...`, `3...` one per
  second (`monster.count` each), then HUNTING (~6.5 b/s) until dawn or 3 minutes, then it vanishes.
* **Win**: chat **`Не может быть...`**, phase FLEEING, vanishes. **Draw**: `Ничья... В следующий раз.`, flees.

### Night 3 — KOCMOC
Monster appears ~20–30 blocks away (STALKING). After 5–15 s it **unexpectedly turns on "KOCMOC" by
Sleeping Hummingbird** (S2C packet → client plays `music.kocmoc`, non-positional, `RECORDS` category,
vanilla music stopped). While the track builds up it sways/dances and creeps closer (≈2 b/s, keeps
~10–15 blocks). **Exactly at 0:46 of the track** (`920` ticks after start, configurable) it switches to
FRENZY: sharp acceleration, chase ≈9 b/s, for 90 s (configurable) or until dawn, then the music fades
and it vanishes. The real track is copyrighted and is **not** shipped; we ship an original placeholder
with a drop at 0:46 and document how to drop in your own legally obtained `kocmoc.ogg` via resource pack.

### Night 4 — BRILLIANT
Appears ~25 blocks away, phase SCREAMING (60 ticks): chat **`BRILIAAAAAAAAAAAAAAAANT`**, `monster.scream`
(long range), screen flash/shake (`ClientHorrorState.flashStartTick`). Then BRILLIANT chase ≈12 b/s
(faster than night 3) for 2 minutes or until dawn.

### Night 5 — CHECK
If the player is indoors (no sky above) the monster **emerges through the floor of the house** 3–4 blocks
away (EMERGING 60 ticks, floor block-crack particles, `monster.emerge`); otherwise from the ground nearby.
Then COMMANDING: chat **`CHECK`** (+ `monster.check`, `chess.check`) and it **summons chess pieces**
around the player (6–20 blocks; pawns ×4, knight ×1, bishop ×2, rook ×1, queen ×1, king ×1, shard
particles). After ~5 s the monster sinks away. **Killing the King = checkmate**: every piece within 64
blocks shatters, the monster reappears briefly (DEFEATED) and says `Мат.`, progression = completed.
Dying → night 5 repeats. Dawn → pieces crumble.

### Chess pieces (unique behaviours)
* **Pawn** (12 HP, ~3 b/s): moves only along cardinal axes toward the player, never retreats; if it
  survives 40 s near the player it **promotes** (PROMOTE 40 ticks) into a Queen.
* **Knight** (30 HP): moves only by **L-shaped leaps** (4+2 blocks) every ~1.5 s, choosing the L target
  closest to the player; leaps over walls; landing next to the player = stomp (6 dmg + knockback).
* **Bishop** (24 HP) — the star:
  * Size 2 × 1 blocks. **Hides behind trees** (finds log trunks, stands on the far side relative to the
    player: HIDE), periodically **PEEKs** out (the player's chance to spot it; glowing eyes).
  * Ambush: when the player is within 24 blocks with line of sight and is *not looking at it*
    (or is within 6 blocks): WINDUP 10 ticks (`piece.windup`) → DASH at **exactly 0.5 blocks/tick =
    100 blocks / 10 s** straight at the player (velocity set every tick), up to 40 blocks / 4 s or until
    impact (7 dmg + knockback), then retreats to another tree (diagonal zig-zag).
  * If the player stares straight at it (look·dir > 0.95, ≤ 32 blocks) it freezes.
  * **Hit by an arrow** (any `AbstractArrow`): cancels the dash, flies back hard (~1.6 b/t horizontal
    + 0.55 up, away from the shooter, knockback resistance 0), STUNNED for 30 ticks — far enough to
    **fall into a river**. In water it cannot swim: sinks, struggles (STUNNED) and takes heavy damage
    until it dies. Never paths into water voluntarily.
* **Rook** (60 HP, ~2 b/s, knockback-immune): moves only along cardinal axes; when the player is aligned
  on X or Z (≤ 24 blocks, LOS): WINDUP 15 ticks → DASH charge ≈14 b/s along the axis; hit = 9 dmg + huge
  knockback; hitting a wall = STUNNED 40 ticks. **Castling**: swaps places with a hurt King (cooldown 30 s).
* **Queen** (80 HP, ~7 b/s): chases; when aligned on any of the 8 directions: WINDUP 8 ticks →
  DASH 0.7 b/t up to 24 blocks; melee 10 dmg.
* **King** (120 HP, ~1.5 b/s): keeps away from the player in single slow steps; every 10 s COMMAND:
  pieces within 24 blocks get Speed I + Strength I (8 s) and retarget the King's attacker.
  Death = checkmate (see night 5).

### Commands — `/chesspeadoor` (op level 2 unless noted)
`status [player]`, `night <1..6> [player]` (set stage), `trigger [player]` (start the stage event
now), `chess [player]` (start a chess game now), `pieces [player]` (summon the night-5 set),
`reset [player]`, `music play|stop`; level 0: `accept`, `decline` (used by clickable chat).

## 7. Chess engine (`com.thechesspeadoor.chess`, pure Java, no Minecraft imports)

Board representation with full legal move generation (castling, en passant, promotion, 50-move rule,
threefold repetition, insufficient material), FEN in/out, UCI move strings. Search: iterative
deepening PVS/alpha-beta, transposition table (Zobrist), quiescence search, null-move pruning, late
move reductions, killer + history move ordering, MVV-LVA, aspiration windows, check extensions,
tapered PeSTO-style evaluation (+ mobility/pawn structure/king safety), small opening book.
Runs off-thread (single daemon executor) with a time budget (default 2.5 s/move) and posts results
back with `server.execute`. Unit tests (JUnit 5, `./gradlew test`): perft (start position to depth 5,
Kiwipete to depth 4, positions 3–5), FEN round-trip, mate-in-1/2 found, draw rules.

## 8. Networking (Code side, internal)

S2C: `chess_open`, `chess_update`, `chess_close`, `horror_state`, `music`. C2S: `chess_move`, `chess_resign`.
Server is authoritative; client may use the shared engine for legal-move highlighting.

## 9. Build & test

```
./gradlew build          # compile + unit tests + jar (build/libs/thechesspeadoor-1.0.0.jar)
./gradlew test           # chess engine tests
./gradlew runClient      # dev client (needs a display; Xvfb works: xvfb-run -a ./gradlew runClient)
./gradlew runServer      # dev server
```
