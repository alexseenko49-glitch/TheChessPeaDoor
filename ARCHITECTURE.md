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

---------------------------------------------------------------------------------------------------

# v2 — "Big update": nights 6–8, move evaluation, the chess lab, chess gear, the generator knight

Everything from v1 stays. **Do not delete or rewrite working v1 systems**; extend them. Ownership rules
from §1 still apply (Code Agent: Java gameplay/worldgen/blocks/items logic/lang/data; Texture Agent:
`client/render/**`, all textures/models/blockstates/items JSON/equipment JSON/particles; Lead: sounds,
build files, this doc, tests in `src/gametest`).

## 10. Story progression v2 (Code)
Stages: 1–5 as before, **6 = rematch**, **7 = ending night**, **8 = base siege (normal ending only)**,
**9 = completed** (`NightProgress.COMPLETED` becomes 9; old saves with stage 6 simply continue at the
rematch). Survive until dawn → +1, die → repeat, as before. Killing the King on night 5 now advances to 6.
Per-player extra persistent data (extend the `NightProgress` record/codec with defaults, or a second
attachment): set of move grades earned in the night-6 game, `secretEnding` flag, scout-learned base data
(base centre BlockPos, base height above surrounding ground, favourite paths), siege results.

## 11. Night 6 — the rematch + move grading (Code)
* Same offer/accept flow as night 2 (reuse it). Engine strength **≈2500 Elo**: a weaker profile of the
  same engine (e.g. node/depth limit + small eval noise + occasional 2nd-best choice); keep night 2 at full
  strength. Loss → counting + hunt as on night 2; win/draw → as night 2.
* **Move grading** for EVERY move (player and monster) by real engine analysis (`chess/MoveGrader`,
  pure Java, unit-tested), run off-thread: search the position before the move (best move + eval, plus
  a shallow depth-2 eval), the position after the played move, and material balance/SEE for sacrifice
  detection. Grades (best → worst; `chess/MoveGrade` enum in this order, CONTRACT):

| # | id | name (ru) | colour | symbol | when (suggested, tune with tests) | monster reacts (chat) |
|---|---|---|---|---|---|---|
| S | `ALIEN` | ALIEN ХОД | dark green `#0B6B2E` | `!!!!` | move after which the mover has a forced mate in ≤ 4 moves that did not exist before (incl. the mating move of a game that ends before move 5) — both sides can get it | if player: «ч...что?! ЭТО НЕВОЗМОЖНЫЙ ХОД, ТЫ... НЕТ! ТЫ МАГНУС?!» |
| 1 | `TOTAL_ANNIHILATION` | ТОТАЛЬНЫЙ ПУТЬ К МАТУ И ПОЛНОЕ УНИЧТОЖЕНИЕ | pink `#FF5FC8` | `!!!!` | starts a forced mate (≥ 5 moves) that did not exist before | «ЧТО?! ТЫ ПОНИМАЕШЬ, ЧТО ТОЛЬКО ЧТО СДЕЛАЛ ЛУЧШИЙ ХОД ВО ВСЕЙ ВСЕЛЕННОЙ!?» |
| 2 | `NETHERITE` | Незеритовый | black-violet `#3B1F4A` | `!!!` | best/only move that sacrifices ≥ a rook (or queen) and leads to a winning eval (≥ +3) | «Что?!» |
| 3 | `BRILLIANT` | Бриллиантовый | light blue `#4FD8FF` | `!!` | best or near-best (≤ 20 cp loss) sound sacrifice of ≥ a minor piece | «BRILIAAAAAAAAAAAANT!» |
| 4 | `GREAT` | Замечательный | dark blue `#1F4FB5` | `!` | best move that is clearly better than the 2nd best (≥ 100 cp), or the only non-losing move | – |
| 5 | `INTERESTING` | Интересный | green `#5DBB3F` | `★` | good move (≤ 50 cp loss) | – |
| 6 | `WEAK` | Слабый | brown `#8B5A2B` | `?` | 50–150 cp loss | – |
| 7 | `MISSED_WIN` | Упущенная возможность | red-pink `#F2607A` | `?` | there was a winning move/forced mate and the played move keeps the game only equal-ish | – |
| 8 | `BLUNDER` | Зевок | red `#E02020` | `??` | ≥ 300 cp loss or hangs a piece | «Я могу забрать твоего/твою (фигура)!» (correct Russian accusative: ферзя, ладью, слона, коня, пешку) |
| 9 | `WORST` | ХУДШИЙ ХОД! | purple `#8E2BD6` | `???` | worst legal move in the position / allows mate in 1 / loses ≥ 900 cp | «Ты сделал самый худший ход... В ИСТОРИИ ЧЕЛОВЕЧЕСТВА И ШАХМАТ!» |
| U | `UNCERTAIN` | НЕОПРЕДЕЛЁННЫЙ | half red / half light blue | `?!` | **player only**: shallow search says it is a blunder (≥ 300 cp) but the full search says it is (near) best | «Так постой Ка... это BRILIAAAAAANT или очередной зевок? Эм? Как мне решить?!» |

  Grades are sent to the client (extend `chess_update` or a new S2C `chess_grade(ply, grade)`).
  **GUI**: a coloured circle badge with the symbol at the top-right corner of the moved piece's destination
  square (latest move) and the grade name + symbol in the move list / status panel.
* **Secret ending unlock**: in ONE night-6 game the player earns all four of ALIEN, BRILLIANT, NETHERITE,
  TOTAL_ANNIHILATION → `secretEnding = true`.

## 12. Night 7 / 8 — the two endings (Code)
* **Secret** (night 7, `secretEnding`): emerges from the floor (EMERGING), lunges; on touching the player
  deals NO damage, phase PETRIFYING (60 ticks) + line «Нет нет... только не это... я превращаюсь в статую,
  НЕЕЕЕЕЕЕЕТ!», then is replaced by the block `chess_monster_statue` (block entity keeps pose = PETRIFYING,
  poseTime, hunch, yaw, head pitch). Story completed. The statue: needs a **diamond or netherite pickaxe**
  (`mineable/pickaxe` + `needs_diamond_tool`), drops itself as an item that keeps the pose (block entity data
  component), placeable, never moves/turns/sounds.
* **Normal** (night 7, otherwise): the monster sends a **scout bishop** (a `BishopEntity` in scout mode:
  synced flag `isScout()`, never attacks, keeps 20–40 blocks away out of sight, hides behind trees, flees if
  looked at). For the whole night it samples the player position (every 5 s) and learns: base centre (most
  visited 8×8×8 cell + where the player spends most time / sleeps), height of the base above the ground
  outside, frequent paths. At dawn it "reports" (particles) → stored on the player.
* **Night 8 siege** (normal ending): the monster appears outside the learned base unexpectedly. If the
  base is high it **climbs the walls** (CLIMBING), clings next to an opening (window/door) and pushes BOTH
  long arms in (phase REACHING, two `monster_arm` entities) that try to grab the player (`isGrabbing`) and
  drag them outside. The player beats the arms back by hitting them (bonus when holding a block) and can
  place blocks into the opening / under it to block climbing. Arm beaten (3 hits) → retracts.
  * Base **> 70 blocks above the ground** and both arms beaten → FALLING → UNCONSCIOUS on the ground until
    morning (still lying there at dawn, then it wakes and vanishes when the player comes close or at noon).
  * Hitting the monster with a **sword**: summons Queens "from the shadows" (dark particles, `queen.shadow_summon`):
    **1** queen if the base is > 70 high, **3** if lower. Surviving the night → completed.

## 13. Generator knight / companion (Code: AI, Texture: visuals)
`CompanionKnightEntity` (`companion_knight`, 0.8×1.6), synced `KnightMood` + `getEnergy()` (see stubs).
Energy = `1 − (currentYear − 1992)/100` (2026 → 66 %). Captive behaviours per the moods' Javadoc (player
enters the room → CAPTIVE_NOTICE once per visit; arrow hits the chamber glass → STARTLED; player within
6 blocks for 30 s → TWITCH; food item thrown through the open `generator_hatch` → APPROACH_FOOD → EATING
(item consumed) → REST → BUMP against the glass on the player's side). Generator shut down (switch after the
puzzle) → chamber glass opens, FREED: tamed to that player, follows, sits, teleports to owner like a wolf;
when the Chess Monster comes within 16 blocks: POUNCING leap onto it → PINNING (rides it, monster phase
PINNED, damage over time, monster thrashes and throws it off after a few seconds, knight stunned briefly).
Monster line on seeing it: «Ты?! Предатель... Ты помогаешь учёному!» (it thinks every player is a scientist).

## 14. The abandoned chess lab (Code: structure + logic, Texture: block visuals)
Underground structure `thechesspeadoor:chess_lab` (rare natural generation in the overworld + `/locate
structure`, plus `/chesspeadoor lab` to build one next to the player). Generated programmatically (custom
`Structure`/`StructurePiece` or a feature that places blocks in code), ~60×20×60, several rooms: entrance
shaft + emergency exit corridor, specimen hall (glass chambers `lab_glass` with dormant pieces — persistent
NoAI piece entities —, one chamber smashed: `cracked_lab_glass` + debris), observation hall with a big floor
chessboard puzzle, archive/library (documents), medical bay (mixed-up vials), personnel offices, equipment
rooms (consoles, old machines), the staff section behind `lab_keypad` + iron door, and the generator hall
(huge generator of `generator_casing` with a `generator_core`, the knight's glass chamber, `generator_hatch`,
`generator_switch`). Story documents (written books / `lab_document` items with lore, ru + en) tell the 1992
story (pieces to help people; volunteer grandmaster from the world top-14; the doctor mixed up the drugs;
scientists fled through the emergency exit; the monster broke its chamber, wrecked the lab and pressed
buttons; pieces turned aggressive, chambers broke, pieces escaped and began infecting animals; the knight was
an ordinary plastic piece without a soul until the experiment).

**Code 4941 chain** (not a plain digit hunt): the memo in the reception says the staff code is two numbers:
Part I = a square number in "Protocol F-92" notation, Part II = the subject's world ranking place written
mirrored. The protocol is explained only in the library (a1 = 1 … h1 = 8, a2 = 9 … h8 = 64). Part I = the
square where White mates in one in the observation-hall floor puzzle (a7 → 49; position must have a UNIQUE
mate-in-1, verify with the engine in a unit test). Part II: the subject's dossier is in the personnel office
which is itself locked by a smaller puzzle; it gives place 14 → mirrored 41. Wrong code → alarm + 10 s lockout.
At least 3 chests are behind riddles (e.g. lever binary combination from a document, a hidden trapdoor
found from document coordinates, a knight's-tour pressure-plate path).

**Gear** hidden in lab chests (Code: items + stats, Texture: textures):
| id | item | stats/special |
|---|---|---|
| `knight_helmet`, `knight_chestplate`, `knight_leggings`, `knight_boots` | Броня коня | iron+ diamond-ish protection, equipment asset `thechesspeadoor:knight`; full set: Jump Boost II + −50 % fall damage |
| `rook_shield` | Щит ладьи | blocks attacks (`minecraft:blocks_attacks` component), 720 durability, +0.5 knockback resistance while held |
| `bishop_sword` | Меч слона | 8 attack damage, right-click: short diagonal dash (6 blocks, cooldown 3 s) |
| `king_pickaxe` | Кирка короля | netherite-level speed/tier, mines 3×3 while sneaking |
| `queen_tribow` | Триолук ферзя | bow that fires 3 arrows in a spread (uses 1 arrow) |
| `lab_document` | Документ | readable lore item (title/text components), many variants via components |

## 15. Blocks (ids CONTRACT; Code registers in `ModBlocks`, Texture makes blockstates/models/textures)
| id | properties | look |
|---|---|---|
| `chess_monster_statue` | `facing` (horizontal) | invisible block shape, BlockEntityRenderer draws the posed monster in stone; item model = small stone statue |
| `lab_wall` | – | old white/grey lab wall tiles, stained |
| `lab_floor` | – | worn black/white checker lab tiles |
| `lab_lamp` | `lit` (bool) | ceiling panel light (light 14 when lit), flickering look |
| `lab_console` | `facing` | old computer terminal with green CRT screen (emissive screen) |
| `lab_glass` | – | thick reinforced containment glass (translucent) |
| `cracked_lab_glass` | – | same, cracked (translucent) |
| `lab_keypad` | `facing` | wall keypad (thin, like a button) — right-click opens the keypad GUI (digits 0–9, C, OK) |
| `generator_casing` | – | heavy dark metal casing with rivets and cables |
| `generator_core` | `active` (bool) | glowing energy core (emissive when active) |
| `generator_hatch` | `facing`, `open`, `half` | small metal hatch (trapdoor-like) |
| `generator_switch` | `facing`, `powered` | big industrial lever |

## 16. Texture/visual deliverables (Texture)
* Monster: animations for the new phases PINNED, CLIMBING, REACHING, FALLING, UNCONSCIOUS, PETRIFYING (stone
  spreading over the body: e.g. lerp to a stone texture overlay); keep all v1 phases.
* `MonsterArmEntity` renderer: long thin arm extending backwards from the hand for `getReach()` blocks,
  clawed hand open/closed (`isGrabbing`), cracks per `getHits()`; reuse monster texture style.
* `CompanionKnightEntity` model/renderer: plastic-looking knight (white/cream old plastic with scratches,
  burn marks), separate eye parts (size/openness per mood; FREED = larger "smiling" eyes — upside-down arcs —
  no mouth), lying-on-side pose for captive moods, small wires/cables attached while captive, energy shown by
  eye glow brightness; all moods animated (notice → look up then lower gaze, startle jolt, tiny twitch,
  shuffle, eat, bump the glass, happy hop, pounce, ride).
* Scout bishop look (`BishopEntity#isScout()`): darker, cloaked/shadowy variant; shadow queens: darker
  translucent variant with smoke (Code tells via a synced flag `QueenEntity#isShadow()`).
* Statue: BlockEntityRenderer using `ChessMonsterModel` in a pose, stone texture `chess_monster_statue.png`.
* Items: knight armor (4 item textures + equipment layers `textures/entity/equipment/humanoid/knight.png`,
  `textures/entity/equipment/humanoid_leggings/knight.png`, `equipment/knight.json`), rook shield (2D item,
  may have a blocking item-model variant), bishop sword, king pickaxe, queen tribow (standby + 3 pulling
  frames, item definition with `minecraft:using_item`/`use_duration` like vanilla `bow.json`), lab document.
* Blocks of §15 (blockstates + models + textures), emissive parts where noted.
* Chess GUI badges: `textures/gui/chess/grades.png` **176×16**: 11 circles of 16×16 in `MoveGrade` order
  ALIEN, TOTAL_ANNIHILATION, NETHERITE, BRILLIANT, GREAT, INTERESTING, WEAK, MISSED_WIN, BLUNDER, WORST,
  UNCERTAIN (split red/light-blue) — plain coloured circles with a dark outline, **no text** (the GUI draws
  the symbol on top with the font). Keypad GUI texture `textures/gui/keypad.png` (176×200, layout in §17).

## 17. Keypad GUI layout (`textures/gui/keypad.png`, 256×256 file, used area 176×200)
Panel at (0,0)-(176,200). Display window at (24,16) size 128×28. Buttons 40×28: rows at y = 56, 92, 128,
164; columns at x = 20, 68, 116. Row1: 1 2 3, Row2: 4 5 6, Row3: 7 8 9, Row4: C 0 OK. Button sprites
(normal / hover) at (0,208) and (40,208), each 40×28. No digits baked in (GUI draws them).

## 18. Sounds v2 (Lead generates; Code uses `ModSounds`)
`knight.whimper`, `knight.happy`, `knight.eat`, `knight.bump`, `knight.startle`, `generator.hum`,
`generator.shutdown`, `keypad.beep`, `keypad.error`, `keypad.success`, `lab.alarm`, `monster.petrify`,
`monster.climb`, `monster.grab`, `monster.fall`, `monster.traitor`, `queen.shadow_summon`,
`chess.grade_good`, `chess.grade_bad`, `chess.grade_secret`.

---------------------------------------------------------------------------------------------------

# v3 — "Expansion": full move evaluation, Chess Infection, miners, Diamond Bird, Chess Spider

Everything from v1/v2 stays and must keep working (45 in-game checks in `src/gametest` are the
regression suite). Ownership rules unchanged (§1, §10 header). **Note:** there was no infection / Chess
Cannon / glue in v1–v2; v3 creates them from scratch.

## 20. Move evaluation v3 (Code: grading + GUI logic; Texture: icons + VFX)
`MoveGrade` keeps the 11 v2 constants and **appends** (CONTRACT order): BOOK, EXCELLENT, GOOD, AVERAGE,
ANTI_SACRIFICE, BROKEN, SACRIFICE, MATE, ROOK_SACRIFICE, EXTREME_BRILLIANT, CHECKWAVE. Add an explicit
quality `rank()` (do not rely on ordinal for "better/worse"). Quality order best → worst:
ALIEN > ROOK_SACRIFICE ≈ EXTREME_BRILLIANT > TOTAL_ANNIHILATION > NETHERITE > BRILLIANT > GREAT > EXCELLENT
> INTERESTING > GOOD > AVERAGE > WEAK > MISSED_WIN > BLUNDER > BROKEN > WORST; specials BOOK, SACRIFICE,
ANTI_SACRIFICE, MATE, CHECKWAVE, UNCERTAIN are shown by condition (precedence below).

| grade | icon (circle colour / white symbol) | condition (real engine analysis) | monster line |
|---|---|---|---|
| BOOK | light brown / open book | move is in the opening book AND within the first 4 moves of that side | – |
| AVERAGE | grey / `?` | 50–90 cp loss | – |
| GOOD | green / check mark | 25–50 cp loss | – |
| INTERESTING | green / `★` | 10–25 cp loss | – |
| EXCELLENT | green / thumbs-up | ≤ 10 cp loss (best or near-best), not GREAT | – |
| GREAT | dark blue / `!` | as v2 | – |
| BRILLIANT | light blue / `!!` | as v2 | «BRILIAAAAAAAAAAAANT!» |
| NETHERITE | black-violet / `!!!` | as v2 | «Что?!» |
| TOTAL_ANNIHILATION | pink / `!!!!` | as v2 | «ЧТО?! ТЫ ПОНИМАЕШЬ ЧТО ТОЛЬКО ЧТО СДЕЛАЛ ЛУЧШИЙ ХОД ВО ВСЕЙ ВСЕЛЕННОЙ!?» |
| UNCERTAIN | half red / half light blue / `?!` | as v2 (player only) | v2 line |
| ANTI_SACRIFICE | dark purple / white piece with red diagonal slash | opponent's last move left a piece capturable where capturing is bad (engine: best capture of it loses ≥ 150 cp vs best move) and the mover does NOT capture it and its move is ≤ 25 cp loss | – |
| WEAK | brown / `?` | 90–300 cp loss | – |
| MISSED_WIN | red-pink / `?` | as v2 | – |
| BLUNDER | red / `??` | as v2 (300–600) | «Я могу забрать твоего (фигура)!» |
| BROKEN | grey-white / `!?` | ≥ 600 cp loss, not the worst move | **silent** |
| WORST | purple / `???` | as v2 | v2 line |
| SACRIFICE | light blue / the sacrificed piece tilted right (variant per piece P/N/B/R/Q) | sound sacrifice (gives ≥ 100 cp material by SEE, loss ≤ 50) that does not qualify for BRILLIANT+ | – |
| MATE | red / white king tilted right | the move gives checkmate (unless ALIEN / ROOK_SACRIFICE) | – |
| ROOK_SACRIFICE "HE SACRIFICES THE ROOOOOOK" | white / white rook | **player only**: the move sacrifices a rook (rook left capturable/ given) and the player has a forced mate after it (or the move itself mates with the rook sacrifice) | plays `grade.rook_sacrifice` (sacraficestherook) + loud chat shout «HE SACRIFICES THE ROOOOOOK!» |
| EXTREME_BRILLIANT | rainbow sectors of the other grades' colours / `!?⭐` | queen-level sacrifice (≥ 800 cp by SEE) that is the ONLY move keeping a winning line (eval ≥ +500 or forced mate; 2nd best ≥ 300 cp worse) | **silent**; starts `music.extreme_brilliant` (Musicforbril, loops) until the game ends |
| CHECKWAVE | dark blue / two pale-blue waves + `!` | the mover gave check on 5 (or more) consecutive own moves | – (animated: wave rings expand from the icon on the 5th check, faster for 6th+) |
| ALIEN | dark green / `!!!!` | **player only**: the player checkmates the monster before move 5 | v2 line |

Precedence for one move: ALIEN > ROOK_SACRIFICE > EXTREME_BRILLIANT > MATE (if none above) …; CHECKWAVE
replaces any normal quality grade (GOOD..GREAT/AVERAGE) on the 5th+ consecutive check but never hides a
special/secret grade or a bad grade; BOOK replaces quality grades in the first 4 moves when in book;
SACRIFICE/ANTI_SACRIFICE replace EXCELLENT/INTERESTING/GOOD. Secret ending mask (ALIEN, BRILLIANT, NETHERITE,
TOTAL) unchanged. Unit tests with concrete positions for every new grade.
GUI: icon atlas **`textures/gui/chess/grade_icons.png` 256×128** = 8×4 cells of 32×32: cell index =
`MoveGrade.ordinal()` (0..21); cells 24..28 = SACRIFICE variants pawn, knight, bishop, rook, queen;
cells 29..31 = CHECKWAVE wave frames (rings) for the animation. Icons are complete pictograms (symbol baked in,
crisp white glyphs with dark outline). Code draws: pop-in scale animation, glow/pulse for special grades,
CHECKWAVE ring animation, the icon at the moved piece's destination square (latest move) and small icons in
the move list. The old `grades.png` may remain for compatibility.

## 21. Miner chess creatures (Code: AI; Texture: models/textures)
All extend `AbstractChessPieceEntity` (actions incl. new `PieceAction.MINE`, `CRASHED`). Spawn in infected
mines around the chess crystal (§24) + spawn eggs. Block breaking must respect a hardness cap and NEVER break
obsidian/crying obsidian/bedrock/reinforced deepslate/end portal frames, and only when `mobGriefing` allows.
* `diamond_rook_miner` (1.0×2.2): diamond rook, miner helmet, diamond pickaxe, "!!" on its back. Digs infected
  mine tunnels, attacks; if the player walls himself in/builds fortifications it tunnels through them toward
  the player (MINE action, break time ≈ hardness-based).
* `golden_knight_miner` (0.8×1.8): all-gold knight, helmet, golden pickaxe, "!?" on its back. Long leaps
  toward the player every ~5 s, **predicts the player's escape direction** (leads the target by velocity), on
  landing breaks a 3-wide × 1-high strip of blocks in front (respecting the cap), funny trampoline "boing"
  `knight_miner.bonk`.
* `copper_bishop_miner` (0.9×1.95): copper bishop, helmet with a headlamp, "!" on its back. Senses the player
  within ~70 blocks through walls; digs toward them or follows their tunnels; on detection charges fast
  (`bishop_miner.alert`). In a 1×2 tunnel, two blocks placed in its path → it crashes (`bishop_miner.crash`),
  lies CRASHED ~5 s, 10 % chance to die from the impact. Cannot break obsidian.

## 22. Diamond Bird (`diamond_bird`, 1.2×0.9; Code AI, Texture model)
Flying diamond-crystal bird. Circles high, dives (`isDiving`), snatches the player (`isCarrying`: player
held under it — make the player a passenger or move them every tick; no dismount by sneaking), carries them
away in a random direction and drops them from height after ~6–10 s. Freed instantly by hitting the bird with
a Chess Cannon shot (bird stunned/killed). Sounds `bird.screech`, `bird.flap`.

## 23. Chess Spider (`chess_spider`, 1.0 wide × 0.5 tall; Code AI, Texture model)
Body = a chess rook lying horizontally, legs = 8 small chess bishops (jointed), tiny cute eyes; must read as
a construction of real chess pieces. Walks on floors, **walls and ceilings** (`getClingFace`), drops onto the
player from the ceiling (`isDropping`), senses vibrations (player footsteps/sprinting/jumping/blocks broken
within ~16 blocks via game events; sneaking is not heard), and **fears the Chess Cannon light** (flees when a
cannon is fired within 16 blocks or a shot passes near; `isScared`). Sounds `spider.skitter/drop/hiss`.

## 24. Chess Infection (Code: system; Texture: blocks/VFX)
Lore: the Chess Monster went mad and began eating the ground; the infection is his. Source = a huge
**chess crystal** (rare structure + `/chesspeadoor crystal`): `chess_crystal_core` (block entity, drives the
spread, emissive, pulsing) surrounded by `chess_crystal` cluster blocks, with infected mine tunnels around it
where miners spawn.
* Blocks: `infected_ground` (replaces grass/dirt/sand surface: black-and-ivory checker cracked soil with
  violet veins), `infected_stone` (replaces stone in mines/near the crystal), `chess_crystal` (translucent
  violet/ivory crystal), `chess_crystal_core`, `chess_glue` (sticky white-amber glue block, place it around
  your house).
* Spread: the core converts nearby surface blocks outward along the surface (2D adjacency), budgeted
  (a few conversions per second, radius cap 48, only loaded chunks); **glue is never converted and blocks the
  spread**, so a ring of glue protects a house. Server-cheap.
* Lethal: a living entity standing on/inside infected blocks (or in the air ≤ 2 blocks above) takes
  `thechesspeadoor:chess_infection` damage that **bypasses invulnerability, creative mode, armour, resistance
  and effects** (damage-type tags) — kills even in Creative with Resistance V within a few seconds; chess
  creatures are immune. Client: violet particles from infected blocks, HUD overlay tint while standing near,
  `infection.ambient` loop, `crystal.hum` near the core, spreading crackle `infection.spread`.
* **Chess Cannon** (`chess_cannon` item): fires a bright `cannon_shot` (cooldown ~1.5 s, durability); on
  impact cleanses infection in a radius (infected blocks → dirt/stone, particles, `cannon.impact`), damages
  chess creatures, frees a carried player from a Diamond Bird, scares Chess Spiders; enough hits on a crystal
  core destroy it (stopping the spread).

## 25. Assets v3 (Texture) — HIGH quality
Models + textures (+ emissive layers where useful) for: diamond_rook_miner, golden_knight_miner,
copper_bishop_miner (helmets, pickaxes, back symbols "!!", "!?", "!", headlamp emissive), diamond_bird
(faceted diamond feathers, wings flapping, talons open/closed), chess_spider (rook body + 8 bishop legs,
cute eyes, wall/ceiling orientation), cannon_shot (glowing orb + trail), all §24 blocks (emissive crystal
core/veins), `chess_cannon` item (2D or handheld), `chess_glue` item, 5 spawn eggs, `grade_icons.png` (§20),
infection particles (`infection_spore`), cannon light particle, HUD infection tint.

## 26. Sounds v3 (Lead)
`grade.rook_sacrifice` (file `sounds/grade/sacraficestherook.ogg`, replaceable), `music.extreme_brilliant`
(file `sounds/music/musicforbril.ogg`, from the user's Musicforbril.mp3), `grade.checkwave`, `grade.pop`,
`infection.ambient/spread/hurt`, `crystal.hum`, `cannon.fire/impact`, `glue.place`, `miner.dig`,
`knight_miner.bonk`, `bishop_miner.alert/crash`, `rook_miner.ambient`, `bird.screech/flap`,
`spider.skitter/drop/hiss`.

---------------------------------------------------------------------------------------------------

# v4 — Pawn Miner, the Chess Realm dimension, Chess Oak, Rookite, Golden Rook

Everything from v1–v3 stays and must keep working. Ownership rules unchanged.

## 27. Pawn Miner (`pawn_miner`, 0.7×1.2; Code AI, Texture model)
A pawn with a miner helmet and a small pickaxe; **glowing "??" on its back** (emissive). Spawns
occasionally in caves and mines **even without infection** (natural spawn underground: dark, below y = 40,
low weight, groups of 1–2; also inside infected mines and in the Chess Realm). Digs toward the player
**very fast** (`digSpeed` ×6 vs other miners, hardness cap 3.5, same safe block-breaking rules as §21 —
never obsidian etc., respects mobGriefing), weak in melee (4 dmg), 16 HP. Uses `PieceAction.MINE/WALK`.
Sounds `pawn_miner.dig`, `pawn_miner.ambient`.

## 28. The Chess Realm (`thechesspeadoor:chess_realm`; Code: dimension, worldgen, portal; Texture: blocks)
* **Portal**: a horizontal **4×4 square ring of oak logs** (`minecraft:oak_log`/`oak_wood`/stripped variants;
  12 logs, the inner 2×2 is the hole) — pour **water** into the 2×2 hole (all 4 cells water) → the water turns
  into `chess_portal` blocks (`portal.open` sound, particles). Entering a portal block teleports to the
  realm (`portal.travel`); a matching portal is built at the arrival point (on a small chess-tile platform),
  and it leads back. Breaking a frame log removes the portal.
* **Dimension**: `data/thechesspeadoor/dimension/chess_realm.json` + `dimension_type/chess_realm.json`
  (overworld-like height, eerie violet/ivory fog & sky via the dimension type / biome effects, no
  bed explosions needed but beds don't set spawn), noise generator with biomes `chess_plains`,
  `chess_forest`, `chess_wastes` (infected-looking). Surface: `chess_grass_block` (checkered top),
  `chess_dirt`, underground `chess_stone`; decorative `chess_tiles`. Features: Chess Oak trees (forest dense,
  plains sparse), `rookite_ore` veins, chess crystals rarely (§24 structure may appear). Music `music.chess_realm`.
* **Spawns in the realm**: ALL chess mobs (pawn, knight, bishop, rook, queen, king pieces; the 4 miners incl.
  pawn miner; chess spider; diamond bird; golden rook) — not the Chess Monster.

## 29. Chess Oak wood set (Code: blocks/recipes/tags/loot; Texture: art)
`chess_oak_log`, `chess_oak_wood`, `stripped_chess_oak_log`, `stripped_chess_oak_wood`, `chess_oak_planks`,
`chess_oak_leaves`, `chess_oak_sapling` (grows a Chess Oak), `chess_oak_stairs`, `chess_oak_slab`,
`chess_oak_fence`, `chess_oak_fence_gate`, `chess_oak_door`, `chess_oak_trapdoor`, `chess_oak_button`,
`chess_oak_pressure_plate`. Vanilla block classes/blockstates (logs `axis`, stairs `facing/half/shape`,
slab `type`, fence 4 sides, gate `facing/in_wall/open`, door `facing/half/hinge/open`, trapdoor
`facing/half/open`, button `face/facing/powered`, plate `powered`). Recipes like oak (log → 4 planks, sticks,
crafting table etc. work via `#planks`/`#logs` tags), all wooden tags (`logs`, `logs_that_burn`, `planks`,
`wooden_*`, `leaves`, `saplings`, mineable/axe, mineable/hoe for leaves). Look: ebony-black bark with ivory
checker grain; planks alternate black/ivory boards like a chessboard; leaves dark violet-green with ivory
flecks.

## 30. Rookite (Code: items/stats/recipes/worldgen; Texture: art)
`rookite_ore` (in chess stone; needs diamond pickaxe), `raw_rookite`, `rookite_ingot`, `rookite_block`,
`rookite_nugget`. Smelting/blasting raw → ingot. **Better than netherite**:
* tools `rookite_sword` (9 dmg), `rookite_pickaxe`, `rookite_axe`, `rookite_shovel`, `rookite_hoe` —
  ToolMaterial: durability 2600, speed 10, +5 attack bonus, enchantability 18, incorrect-for tag like
  netherite;
* armor `rookite_helmet/chestplate/leggings/boots` — protection 4/7/9/4, toughness 4, knockback
  resistance 0.15, equipment asset `thechesspeadoor:rookite`, fire-resistant item entity;
* `rookite_shield` — blocks attacks (`BLOCKS_ATTACKS`), 1200 durability, like the v2 rook shield.
Crafted from ingots with normal tool/armor shapes. Look: deep slate-grey metal with ivory/ebony checker
inlay and violet sheen; tools with rook-crenellation details.

## 31. Golden Rook (`golden_rook`, 1.0×1.9; Code AI, Texture model)
Peaceful golden rook of the Chess Realm (also spawns rarely near chess crystals). Admires gold: when a
**gold ingot** item is thrown near it (or a player right-clicks it with one), it picks it up (`accept`),
examines it for ~3 s (`isBartering`, shaking, battlements opening), then drops a reward from loot table
`thechesspeadoor:gameplay/golden_rook_barter`: mostly string (3–9), sometimes gold nuggets, rookite nuggets,
chess oak saplings, rarely **netherite ingot** (~3 %). Ignores other items. Gets angry if hit (runs away,
no barter for 60 s). Sounds `golden_rook.ambient/accept/barter/refuse`.

## 32. Assets v4 (Texture) — high quality as before
Models + textures + emissive layers for `pawn_miner` (glowing "??" on back, helmet + headlamp, pickaxe) and
`golden_rook` (polished gold rook with face, little arms to hold the gold, shimmering sparkles, bartering
animation). Blocks/items: portal (animated, translucent, chess-violet swirl with checker pattern), realm
blocks, the full Chess Oak set (incl. door/trapdoor textures and item sprites), Rookite ore/raw/ingot/nugget/
block, 5 tools, 4 armor items + equipment layers `rookite` (humanoid + humanoid_leggings), shield item, spawn
eggs `pawn_miner_spawn_egg`, `golden_rook_spawn_egg`.

## 33. Sounds v4 (Lead)
`pawn_miner.dig`, `pawn_miner.ambient`, `chess_portal.ambient/open/travel`,
`golden_rook.ambient/accept/barter/refuse`, `music.chess_realm` (original track).

---------------------------------------------------------------------------------------------------

# v5 — Realm biomes & own terrain, chess-stone ores, Giant Chess Monster boss, Extreme Mode, fixes

Everything from v1–v4 stays and must keep working. Ownership rules unchanged.

## 34. Realm terrain & biomes (Code: generator/worldgen; Texture: blocks)
* **Own terrain, not overworld-like**: a custom `ChunkGenerator` (`thechesspeadoor:chessboard`, codec-registered,
  used by `dimension/chess_realm.json`). The world is a **broken giant chessboard**: the surface is made of
  8×8-block cells; each cell is a flat plateau whose height comes from a low-frequency noise quantised to steps
  (cliffs between cells), cells alternate light/dark top blocks per biome (giant checker pattern visible from
  above), occasional **floating cells** (islands hovering above), **bottomless chasms** (missing cells down to
  the void-lit infected bottom), 3D-noise caves below, **no oceans** (only small fresh pools in Пресенский).
  Giant **chess-piece spires** (huge pawn/rook/bishop statues of chess stone, 20–40 blocks) as features. Biomes
  are still read from the biome source so features/ores/spawns per biome work (`applyBiomeDecoration`).
* **Biomes** (replace the v4 three, keep them only if still useful; all chess mobs spawn in all of them):
  | id | ru name | ground (light / dark cells) | trees |
  |---|---|---|---|
  | `zashakhmatye` | Зашахматье | chess_grass_block / chess_dirt, dense fog | Chess Oak (dense, tall) |
  | `ladvosye` | Ладьвосьий биом | `rook_stone` / `rook_gravel` highlands, rook-tower pillars | sparse Ebony Pine |
  | `posland` | Послэнд | `ivory_sand` / `ivory_grass_block` open plains, pawn statues | Ivory Birch groves |
  | `presensky` | Пресенский биом | `ebony_mud` / `ebony_moss` wetland with fresh-water pools | Ebony Willow (drooping) |
* **New blocks**: grounds `rook_stone`, `rook_gravel` (falls), `ivory_sand` (falls), `ivory_grass_block`,
  `ebony_mud`, `ebony_moss`; wood sets (log, stripped log, wood, planks, leaves, sapling, stairs, slab, door,
  trapdoor, fence, fence gate, button, pressure plate) for `ivory_birch`, `ebony_pine`, `ebony_willow`
  (ids `<wood>_log`, `stripped_<wood>_log`, `<wood>_wood`, `<wood>_planks`, `<wood>_leaves`, `<wood>_sapling`,
  `<wood>_stairs`, `<wood>_slab`, `<wood>_door`, `<wood>_trapdoor`, `<wood>_fence`, `<wood>_fence_gate`,
  `<wood>_button`, `<wood>_pressure_plate`) — all recipes/tags like oak.

## 35. Chess-stone ores (Code: blocks/loot/tags/worldgen; Texture: ORIGINAL art, do not copy vanilla pixels)
`chess_coal_ore`, `chess_iron_ore`, `chess_copper_ore`, `chess_gold_ore`, `chess_redstone_ore` (lit property like
vanilla redstone ore), `chess_lapis_ore`, `chess_diamond_ore`, `chess_emerald_ore` — chess stone background with
the familiar ore colours, drops exactly like the vanilla ores (fortune, silk touch, XP), in the matching
`#c:ores/*` + vanilla `#minecraft:*_ores` tags, mining levels like vanilla. The realm generates these instead of the
vanilla ores.

## 36. Giant Chess Monster boss (`giant_chess_monster`; Code: fight; Texture: renderer)
Appears on **night 12** (the 12th night of the world in the overworld, once per player per world; and every 12
nights after that in Extreme Mode) or with **`/chesspeadoor boss [player]`**. It rises out of the ground (EMERGING)
~20 blocks from the player: its **waist is at ground level** — legs stay buried in the mines; only torso, head and
the very long arms are visible (model = ChessMonsterModel × `SCALE` 12, ~18 blocks above ground). Boss bar
«Шахматный Монстр». Attacks (`BossPhase`): SLAM_LEFT/RIGHT (arm slams at the player's position: shockwave
damage + knockback in radius 5, breaks soft blocks, camera shake), SWEEP (arm sweeps the ground), GRAB (hand
closes on the player, lifts and throws), ROAR (shake + summons chess pieces), SUMMON. Moves by sinking and
re-emerging near the player when far. Vulnerable: full damage on the head when it is low (STAGGER after a
slam the arm stays down 3 s — hitting the hand/arm also hurts), arrows/cannon to the head. 1000 HP; at 50 % it
summons a piece wave; DYING sinks back; drops rookite blocks, a `chess_monster_statue` and story XP.
Music `music.boss` while near.

## 37. Extreme Mode (Code)
Boolean **game rule** `thechesspeadoor_extreme_mode` (Fabric game-rule API) — default false, editable on the
Create World → Game Rules screen (category «TheChessPeaDoor»), and via `/gamerule`. When on, everything is
**MUCH** harder:
* **No wood by hand**: logs never drop without an axe. Gravel drops flint 100 %; 2 flint in the inventory grid
  → `flint_knife` (Каменный ножик, 12 durability, breaks very fast). Using/breaking a log with the knife drops
  `wood_chips` (Частички дерева, 1–2, 25 % chance nothing) and damages the knife; 4 wood chips → 1 planks.
  So a crafting table costs ~16+ chips and several knives.
* All tools/armor durability ×0.33; player block-break speed ×0.6; hunger drains ×2; natural regeneration
  off (healing only from food saturation boost or potions); player max health 14 HP.
* Ores: 35 % chance an ore crumbles and drops nothing (iron, gold, diamond, emerald, rookite).
* Hostile mobs (vanilla and chess) +100 % health and +50 % damage; chess-monster night events every night start
  within 10 s, the monster is 25 % faster; it also stalks in daytime sometimes (sightings).
* Infection spreads ×3; beds never skip the night (Extreme only, the story sleep hook stays).
* A red «EXTREME MODE» title + `extreme.sting` sound when a player joins such a world.

## 38. Bug fix: Copper Bishop Miner texture glitch
After the copper bishop miner kills the player its rendering breaks (unrecognisable geometry) until it is hit.
Likely cause: renderer math based on the target/charge direction or the headlamp beam becomes NaN/infinite when
the target is gone (dead player) — the Texture side must make the renderer robust (finite checks, sensible
defaults, no division by zero) and the Code side must reset its synced/charge state when the target dies.

## 39. Assets v5 (Texture) — high quality, original
Biome blocks of §34 (3 wood sets with distinct looks: Ivory Birch = ivory bark with black checker marks, pale
leaves; Ebony Pine = jet-black bark, dark needles; Ebony Willow = twisted dark-violet bark, drooping hanging
leaves; grounds), 8 chess-stone ores (§35, redstone lit variant), items `flint_knife`, `wood_chips`, spawn egg
`giant_chess_monster_spawn_egg`, the boss renderer (§36: scaled model, sunk to the waist, arm/slam animations per
BossPhase, emissive eyes, dust at the waistline, culling box enlarged), fix §38.

## 40. Sounds v5 (Lead)
`boss.emerge/roar/slam/sweep/hurt/death`, `music.boss`, `extreme.sting`, `knife.scrape`.

---------------------------------------------------------------------------------------------------

# v6 — Trian: a new time of day in the Chess Realm

## 41. Trian (Code: realm clock, sleep, sync; Texture: sky visuals)
* The Chess Realm gets **its own clock** with a cycle **day (12000) → night (12000) → Trian (4800 ticks ≈ 4 min)
  → day**, total 28800 ticks, persisted (SavedData), independent of the overworld. Inside the realm everything
  that asks the level for the time of day (sky light, mob spawning, `isDarkOutside`, beds, the night director if
  relevant) must see this clock mapped to vanilla time: day/night map linearly to vanilla 0..23999; during
  Trian vanilla time is held at the early-dawn value (≈ 23000–23999, light rising slowly) so lighting is a
  dim, eerie half-light. `/time` in the realm should still work sensibly; `/chesspeadoor trian` jumps the realm
  clock to the start of Trian (op, for testing); `/chesspeadoor realmtime` prints phase + ticks.
* **Sleeping**: beds work in the realm (no explosion; enable in the dimension type; respawn point may be set).
  You can sleep **at night and during Trian**. When all players in the realm sleep (vanilla sleep percentage
  rule): **sleeping at night wakes you into Trian (not day)**; sleeping during Trian wakes you at the start of
  day. Overworld sleeping is unchanged.
* **Sync**: S2C payload with the realm clock (on join/dimension change + every second) → the Code side writes
  `client/RealmSkyState` (`inTrian`, `trianProgress`, `trianBlend` (fade ~600 ticks at both ends), `realmTime`).
* **Look** (Texture side, client): during Trian the sky, fog and horizon are **green** (not day yellow/white,
  not night black/grey: deep emerald → pale mint near the horizon, faint green haze), the sun and moon are
  hidden and instead a **big green triangle** crosses the sky (rises at Trian start, sets at the end) with
  **three smaller green triangles at its three corners**; soft glow halo; optional green shimmering "stars".
  Implement with the 1.21.11 sky rendering hooks (check what exists: `SkyRenderer`, `LevelRenderer`,
  DimensionSpecialEffects / environment attributes, Fabric `DimensionRenderingRegistry` if present, else a
  mixin) — blend by `trianBlend`. Texture `textures/environment/trian.png` (+ halo). Lang «Триан» / "Trian".
* Sounds (Lead): `trian.begin` (a chime when Trian starts), `music.trian` (ambient).

---------------------------------------------------------------------------------------------------

# v7 — Realm structures & new enemies, Trian spawns, food mobs, the Chess City, the White Army

Everything from v1–v6 stays and must keep working. Ownership rules unchanged. Entity classes / synced getters
already exist as stubs (`entity/army`, `entity/city`, `entity/hostile`, `entity/creature/{CheckerBoar,EbonyHen,
Trigon}Entity`), types are registered in `ModEntities`, sounds in `ModSounds` (v7 block). The Code side fills the
behaviour (may add, never rename contract getters); the Texture side makes models/renderers/art.

## 42. New realm structures & enemies (Code: structures/AI/loot; Texture: art)
Structures are generated in the Chess Realm only (same programmatic approach as the v2 lab: a `Structure` +
`StructurePiece` builder, registered `structure`, `structure_set`, biome tags; spacing so a player meets one every
few hundred blocks). Every structure has **loot chests** with `loot_table/chests/<id>.json` (realm resources:
rookite nuggets/ingots, gold, iron, diamonds rarely, chess berries, food, chess-oak saplings, enchanted books,
mod gear rarely, Trian shards in Trian shrines).
| id | ru | where | contents |
|---|---|---|---|
| `black_outpost` | Чёрный аванпост | all biomes | small dark watchtower (`black_brick`), 2–4 black pieces + 1 `black_sentinel`, 1 chest at the top |
| `black_castle` | Замок Чёрных | `ladvosye`, `zashakhmatye` (rare) | walled keep with 4 corner towers, gatehouse, courtyard, throne hall; garrison = black pieces (pawns, knights, bishops, rooks, a queen) + 3–4 sentinels + a **black King** (the existing `king`, persistent) in the throne hall; 4–6 chests + a treasure chest (`chests/black_castle_treasure`) behind the throne. **Raid target** (§47). |
| `fallen_crypt` | Склеп павших фигур | underground, all biomes | corridors of `black_brick`/`chess_tiles` with broken piece statues, a `checker_wraith` mob spawner, 2–3 chests |
| `trian_shrine` | Трианское святилище | `posland`, `presensky` | ruined ring of green-veined pillars around a triangle altar (`trian_altar`); 1 chest; during Trian the altar glows and Trigons gather there |
| `chess_city` | Город шахмат | `posland`, `zashakhmatye` (rare, flat area) | §45 |
**New enemies**:
* `black_sentinel` (1.1×2.4, 60 HP, 9 dmg, armor 10): castle/outpost guard; shield blocks projectiles from the
  front (`isShielding`), WINDUP → shield bash DASH (strong knockback), slow. Spawns only from structures (persistent)
  + rarely at realm night. Drops iron ingots and rookite nuggets.
* `checker_wraith` (0.7×1.9, 24 HP, flying, phases through 1-thick walls of non-hard blocks, touch → Weakness 5 s):
  crypt spawner + realm night in dark places.
* `trian_hunter` (0.9×1.3) — see §43.
New blocks (Texture art, Code registration): `black_bricks`, `black_brick_stairs`, `black_brick_slab`,
`black_brick_wall`, `cracked_black_bricks`, `ivory_bricks` (+ stairs/slab/wall, city walls), `trian_altar`
(emissive green triangle top, `lit` property during Trian).

## 43. Trian gets its own life (Code; Texture art)
Day = peaceful mobs spawn, night = hostile. **Trian = the time of triangles**:
* Normal spawning of both peaceful (creature) and hostile (monster) mobs is **paused** in the realm during Trian;
  instead only Trian creatures spawn:
  * `trigon` (0.8×0.8, AMBIENT, flying, passive, flees players; glowing green triangle with 3 orbiting little
    triangles) — drops 1–2 `trian_shard`; gathers at trian shrines.
  * `trian_hunter` (hostile, fast, cloaked = near-invisible shimmer while still, pounces from 6 blocks; 30 HP).
  Both **dissolve** (green particles, `trigon.dissolve`) when Trian ends.
* **Trian bloom**: during Trian crops, saplings and chess berry bushes in the realm grow ×4 (extra random ticks
  near players), and every existing **white piece** is easier to tame (chance ×2) — "белые фигуры выходят в Trian".
* **Trian shard** uses: `trian_lantern` (light 15, green glow; 4 shards + lantern), `trian_tonic` (drinkable:
  Night Vision 2 min + Speed I 1 min; shard + water bottle + chess berries), `trian_compass` (points to the nearest
  `chess_city` or `black_castle`, toggles on use; 4 shards + compass).
* Short action-bar message when Trian starts: «Наступил Триан: время треугольников» (lang).

## 44. Peaceful food mobs & food (Code; Texture art)
The realm now feeds you:
* `checker_boar` (Шашечный кабан, 0.95×0.9, 14 HP): checkerboard-hide boar, herds of 2–4 in all biomes (more in
  `posland`/`zashakhmatye`). Adults charge back once when hit (3 dmg) then flee. Breed/tempt with `chess_berries`.
  Drops `raw_checker_pork` 1–3 (`cooked_checker_pork` when on fire), `checker_hide` 0–1 (crafts into leather 1:1).
* `ebony_hen` (Эбеновая курица, 0.45×0.75, 6 HP): black hen with an ivory crown-comb; flocks of 2–4; slow
  falling flap like a chicken; lays `ebony_egg` every 5–10 min; drops `raw_ebony_chicken`, feathers.
  Tempt/breed with `chess_berries` or seeds.
* `chess_berry_bush` block (like sweet berries: 4 ages, no thorn damage; generated in all realm biomes,
  more in `presensky`) → `chess_berries` (food 2, plant it).
* Food: `raw_checker_pork` (3) / `cooked_checker_pork` (8, sat 0.8), `raw_ebony_chicken` (2) /
  `cooked_ebony_chicken` (6), `ebony_egg` (ingredient; recipe `ebony_omelette` = egg + berries in a bowl → 7),
  `chess_berry_pie` (berries + ebony egg + sugar → 8). Smelting/smoking/campfire recipes.
  Item tags `c:foods/*`.

## 45. Chess City (Code: structure/AI/trades; Texture: art)
A walled **castle-town**: square curtain wall of `ivory_bricks` with crenellations (rook-style), four towers,
a big gate with **two `rook_guard`s** standing at the gate (persistent, return to their post), streets of
`chess_tiles`, 6–10 small **houses** (chess-oak/ivory-birch planks, roofs of black/ivory stairs, beds, a chest in
each, lanterns), a central plaza with a big chess statue, a market (barrels, chests), a bell (vanilla bell rings
`city.bell` when the player enters first time). Inhabitants: 6–12 `chess_citizen`s (persistent), 4 trades
(`getTrade()`): farmer, smith, scribe, jeweller — vanilla merchant UI, emeralds **and gold** as currency
(offers: chess berries, food, rookite nuggets, trian shards, chess oak saplings, enchanted books, maps
(`trian_compass`), gold ↔ emeralds, the mod's tame items…). Citizens flee hostiles and go inside at night.
`rook_guard` (1.2×2.8, 120 HP, halberd 12 dmg): attacks hostile mobs (incl. black pieces) near the city; attacks a
player only if he hurts a guard or a citizen (then all guards of that city are angry at him for 5 min).
Hostile mobs don't spawn inside city bounds.

## 46. White pieces (Code: AI/taming; Texture: white variants)
Rare **white** versions of all six pieces roam the realm (`white_pawn`…`white_king`, CREATURE category, low
weight; king and queen very rare; more often during Trian). Untamed: wander, **never attack a player** unless that
player hit them (then fight back like neutral mobs). **Tame with gold**: right-click with a gold ingot (or gold
block = ×4 chance): pawn 33 %, knight/bishop 20 %, rook 15 %, queen 10 %, king 8 % per ingot (×2 in Trian);
hearts / smoke particles, sounds `white_piece.tame/tame_fail`. Tamed pieces: follow the owner, sit/stay toggle by
right-click (no item), fight what attacks the owner and what the owner attacks (never the owner, never other tamed
white pieces or the owner's pets), heal with gold nuggets / chess berries. **Equipment**: right-click a tamed piece
with a **pickaxe** or **sword** (any tier) → it takes it into its main hand (old one dropped); Shift+right-click with
an empty hand takes it back. Sword = +sword damage; pickaxe = may mine (§47). Piece-specific movement as the black
ones (knight leaps, bishop dashes diagonally, rook charges, queen dash). White pieces never take damage from the
owner's attacks/arrows.

## 47. The White King & army command (Code: screen + server logic; Texture: GUI art)
Only the owner of a **tamed white King** can command; the army = all tamed white pieces of that owner within
96 blocks of the king (loaded). **Shift + right-click the king** (empty hand) → `ArmyCommandScreen` (Code,
`client/screen`): shows the army (count per kind; how many have pickaxes / swords; current order; base position)
and buttons:
* **Следовать** (FOLLOW) / **Стоять** (STAY);
* **Охранять базу** (GUARD) — base = where the king stands now (radius 24; shown in the menu); pieces patrol it and
  attack every hostile mob inside; the base is remembered;
* **Добывать ресурсы** (MINE) — only pieces **holding a pickaxe** go (others keep guarding/following, menu says how
  many have pickaxes; with zero, the button is disabled with the hint «Дайте фигурам кирки»). Miners walk to a spot
  near the base, dig a staircase/branch tunnel down to y≈20 (vanilla tool rules: a stone pickaxe can't mine
  diamond etc.; never break chests/beds/doors/the base area/blocks containing water flow), pick up the drops of
  ores they break (+ some cobble), wear the pickaxe (it can break → the piece comes back empty-handed), come back
  every ~3 min or when their 9-slot bag is full and **deposit into a chest at the base** (nearest chest within the
  base radius; if none, drop at the king). Mining progress is not simulated in unloaded chunks (keep it near).
* **Налёт** (RAID) with a target choice: **«Ближайший замок Чёрных»** (black_castle or black_outpost, located with
  the structure lookup within 2000 blocks in the realm), **«Ближайшая деревня»** (vanilla village, overworld). The
  army marches there (whole army incl. the king; pieces without swords fight with base damage, the menu
  recommends swords: «Рекомендуется дать фигурам мечи»), fights all hostile/black pieces (castle) or villagers'
  defenders (village: iron golems attack them, villagers flee), then **loots** the structure's chests into their
  bags and returns to the base to deposit; status line in the menu (marching / fighting / looting / returning,
  surviving count). A raid on a castle ends when its black King is dead (drops `black_crown` trophy).
  Chunk-loading: while marching the army keeps its chunks loaded (ticket like an ender pearl), max 1 active raid.
* **Отставить** — cancel and come back.
Networking: C2S `army_command` (order, target), S2C `army_status` (counts, order, base, raid status); opening via
the server interaction (`mobInteract` with shift). The screen uses `textures/gui/army_command.png` (Texture,
256×200 frame with a chessboard border, crown header, button slots) if present, else a plain panel.
Items: `black_crown` (raid trophy; jeweller citizens buy it for lots of emeralds), spawn eggs for all new mobs.

## 48. Assets v7 (Texture) — high quality, original, as before
Models + renderers + textures (+ emissive layers where glowing) for: `black_sentinel`, `checker_wraith`
(translucent), `trian_hunter` (cloak shimmer, emissive triangle mask), `trigon` (emissive, spinning with orbiting
triangles, fade), `checker_boar` (+ baby), `ebony_hen` (+ baby, flap), `chess_citizen` (4 outfit variants),
`rook_guard` (white armoured rook with halberd), the **six white pieces** (ivory/marble versions of the existing
piece models, gold trim; tamed = small gold collar/crest; held pickaxe/sword rendered in hand; order indicator
optional). Blocks: black bricks set, cracked black bricks, ivory bricks set, `trian_altar` (+ lit), `trian_lantern`,
`chess_berry_bush` (4 ages). Items: all foods, `chess_berries`, `checker_hide`, `trian_shard`, `trian_tonic`,
`trian_compass` (animated needle like the vanilla compass if feasible, else static), `black_crown`, spawn eggs.
GUI `textures/gui/army_command.png`. Preview sheets as before.

## 49. Sounds v7 (Lead)
Every id in the `ModSounds` v7 block.

---------------------------------------------------------------------------------------------------

# v8 — The White Army grows up: mine flag, bases & rebuilding, capturing, delivery, crafting, feeding

Everything from v1–v7 stays and must keep working. Ownership rules unchanged. Contract additions already in code:
`PieceAction` += `EAT, BUILD, CRAFT, THROW`; `ArmyOrder` += `BUILD, GARRISON`; `ModSounds` v8 block
(`piece.eat`, `army.deliver`, `army.craft`, `army.build`, `territory.capture`, `mine_flag.place`, `base.claim`).

## 50. Mine flag (Code: item/block/AI; Texture: art)
New item+block **`mine_flag`** (Флаг шахты): a short post with a white pennant showing a crossed pickaxe on a chess
square. Right-click a block with it → places the flag block (horizontal `facing` = the player's look direction,
block entity stores the owner UUID); sound `mine_flag.place`. One flag per owner (placing a new one replaces the old
one, which drops). **Miners of that owner's army (§47 MINE) dig at the flag**: they enter there and drive their
staircase/tunnels **in the flag's facing direction** (fan out ±1 tunnel apart), deliver as before. Without a flag the
v7 behaviour stays. The army menu shows the flag position ("Шахта: x y z" or "Шахта: не указана — поставьте Флаг
шахты"). Recipe: 3 sticks + 1 white wool + 1 iron ingot (shaped like a flag).

## 51. Bases with the Black Crown (Code: logic + `BaseCommandScreen`; Texture: GUI art)
`black_crown` (v7 trophy) gets a data component `crown_castle` (dimension + castle bounding box/center) set when it
drops from a castle King. **Right-click any block with a Black Crown** (owner of a white king) → opens
`BaseCommandScreen` for that spot:
* **«Сделать базой»** — sets the army base here (radius 32, remembered; replaces the GUARD base). If the spot is
  inside a castle/outpost whose black King/garrison is dead (raided) it becomes a **captured territory** (§52).
* **«Перестроить под белый»** (only when the base is a captured castle/outpost) — order BUILD: pieces convert the
  structure block by block (visible, BUILD animation, `army.build`, ~2 blocks/s for the army): `black_bricks` /
  stairs / slab / wall / cracked → the `ivory_brick` equivalents (keep state properties), black decoration → white.
  **Materials** come from chests/barrels inside the base radius: 1 "white stone" item per converted block
  (ivory bricks, ivory sand, quartz, diorite, calcite, bone block; bone meal = ½). Missing materials → the pieces
  wait, the menu shows «Нужно белого камня: N».
* **«Построить домик»** (+count) — pieces build a small white house (5×5×4: ivory brick walls, chess-oak plank floor
  and roof, door, 2 windows, a bed if a bed item is available, lantern) on free flat ground in the base; costs
  **32 planks (any) + 20 white stone + 2 glass** from the base chests per house. Queue of houses.
* Status: materials present / needed, progress %, builders count.
* **Crown on your White King**: right-click your tamed White King with a Black Crown that has `crown_castle` → that
  castle **immediately becomes yours** (captured territory + base set there): any remaining black garrison inside
  surrenders (smoke, removed), crown consumed, title «Замок теперь ваш!», sound `territory.capture`.

## 52. Capturing territory (Code)
Army menu raid buttons get a mode: **Налёт** (loot, as v7) or **Захват** (capture). Capture targets: Black Castle,
Black Outpost (realm) or village (overworld). The army marches, defeats the defenders (castle: the black King
must die; outpost: all black pieces/sentinels; village: all iron golems — villagers are never hurt), then the
structure becomes a **territory** of the owner (SavedData `thechesspeadoor_territories`: owner, kind, dimension,
bounding box). Effects: a white banner is placed at the centre; no black pieces / sentinels spawn or survive inside
(structure spawn override suppressed for captured boxes); village: its villagers give the owner the Hero of the
Village discount (re-applied every 5 min while near) and its golems are not hostile to the army anymore;
**garrison**: up to 3 pieces (prefer rooks, then pawns; never the king) get order `GARRISON` and guard the
territory permanently; the rest return home with any loot. Territories are listed in the army menu (kind + coords,
up to 5) with «Освободить» (release) per entry. `/chesspeadoor army capture_castle|capture_village` for tests.

## 53. Dual wield: sword + pickaxe in raids (Code; Texture: render off-hand)
A piece holding a sword that is given a **pickaxe** puts it in the **off-hand** (and vice versa: pickaxe in main, sword
→ off-hand swap so the sword is main). Shift+RMB empty-hand takes back the off-hand item first, then the main.
During raids/captures, pieces with a pickaxe (either hand) **break blocks that block their path** to an enemy,
a chest or the destination (path stuck ≥ 2 s): only blocks a player could mine with that pickaxe tier, never
bedrock/obsidian/chests/spawners/beds/doors of captured territories, respects `mobGriefing`; drops go into their
bag. The menu counts "с кирками" for either hand. Texture: render the off-hand item on the other side of the piece.

## 54. Delivering loot to the player (Code)
New menu toggle **«Добычу: игроку / в сундук»** (default игроку). With «игроку»: pieces returning from raids/mining
(and the v7 `/army` loot) walk to the **owner** (if online, same dimension, within 256 blocks — else fall back to
the base chest) and **throw** their bag items at the player one stack every 10 ticks (THROW animation, `army.deliver`,
item entities with pickup delay 0 aimed at the player). If the player's inventory has **fewer than 3 free slots**,
the piece stops and waits next to the player (action-bar «Фигуре некуда положить добычу: освободите 3 слота»)
until at least 3 slots are free, then continues. When it starts delivering, the owner gets a chat line with a
clickable **[Не надо мне]** (runs `/chesspeadoor army decline <id>`, permission level 0, owner only) — §55.

## 55. "Не надо мне" → the piece crafts (Code)
If the owner declines, that piece keeps its bag and looks for a **crafting table within 100 blocks** (scan loaded
chunks; nearest reachable). None → it follows the owner (order unchanged otherwise) and retries every 30 s. Table
found → walks there and **crafts** (CRAFT animation, `army.craft`, 2 s per item) using vanilla crafting recipes
from its bag materials, in this priority:
1. a better **weapon** for itself (sword; the best tier it can make: diamond > iron > stone(cobblestone)...),
   then a **pickaxe** if it has none;
2. **armour** for itself (helmet, chestplate, leggings, boots; best tier available) — pieces wear armour in the vanilla
   armour slots (protection applies; Texture renders it, §57);
3. armour/weapons for **other army members** that lack them (nearest first): it throws the item to them (THROW),
   they equip it;
4. leftovers: back to the delivery logic (player, or the base chest).
Sticks/planks are crafted from logs as needed. Tools already better than craftable ones are kept.

## 56. Feeding (Code; Texture: animation)
Right-click a tamed piece with **any food** (not only gold nuggets/berries): it takes one, plays **EAT** (≈30 ticks:
bobbing, item crumb particles of that food, `piece.eat` sounds), heals `nutrition × 2` HP, hearts; pieces at full
health still eat (small "happy" bounce), max once per 2 s.

## 57. Assets v8 (Texture) — high quality, original, as before
* `mine_flag` block (model: post + pennant with the pickaxe emblem, 4 facings) + item sprite; preview.
* `textures/gui/base_command.png` 256×200 in the same style as `army_command.png` (crown header, materials panel,
  progress bar, 4 button rects) — report the layout.
* White pieces: **off-hand item** rendering; **armour rendering** on the piece models (per slot, per vanilla
  material: leather/chain/iron/gold/diamond/netherite + rookite if possible — e.g. helmet = cap on the head part,
  chestplate = band/plates on the body, leggings/boots = bands near the base; tinted per material, trims not
  needed); animations for `EAT` (bob + head dip), `BUILD` (hammering lean), `CRAFT` (busy shuffle), `THROW` (lean back +
  fling); a small white-banner/flag cue optional for `GARRISON` pieces.
* Black Crown item: optional variant sprite when it has `crown_castle` (a glint is enough — vanilla enchant glint via
  item model is fine) — skip if it needs code.
* Previews: `tools/textures/previews/v8_*.png`.

## 58. Sounds v8 (Lead)
Every id in the `ModSounds` v8 block.

---

# v9 — Room Divider, Intelligence levels, Countries (the biggest update)

Ownership as §1. Code Agent owns all new Java under `src/main/**`, lang, data, `client/{network,screen,sound}`, and adds new enum constants (append-only) and new ModSounds/ModEntities/ModItems registrations itself. Texture Agent owns `client/render/**` and all assets (textures, models, items, blockstates, GUI). **Commit after every phase** (the session may be cut off at any time). Ids below are the contract.

## §59 Room Divider (`thechesspeadoor:room_divider` item)
- White King menu gets a «Комнаты» page: list of army members (kind + short id); clicking one writes `thechesspeadoor:room_target` data component (entity UUID + display name) into the Room Divider held in the main hand (if none held: message).
- Using the item: 1st click on a block = corner A, 2nd = corner B → box stored on the piece (`room` BoundingBox in ArmyData); piece then idles/sleeps inside its room when ordered GUARD/STAY at base. Shift+use clears. Particles outline the box while held.
- Pieces can open doors (all levels): GroundPathNavigation canOpenDoors + OpenDoorGoal(closeDoor=true).
- Texture: item `room_divider` (white measuring-rod with gold ends), variant model `room_divider_bound` via `minecraft:has_component` on `thechesspeadoor:room_target`.

## §60 Intelligence (per piece, level 1..5, default 1 = v8 behaviour)
- Stored on WhitePieceEntity (`Intellect` int, synced `DATA_INTELLECT`). White King menu «Интеллект» page: select a member, button «Прокачать»; cost taken from player inventory: L2 = 16 iron + 8 books, L3 = 8 gold + 4 diamonds + 16 books, L4 = 8 diamonds + 4 emeralds blocks + 1 enchanting table, L5 = 2 netherite ingots + 1 nether star. Show cost; disabled if missing.
- Any level: player can give items into the piece bag (Shift+RMB with an item that is not tool/armour/food → into bag).
- **L2:** golem tactic (take 3 dirt/blocks (prefer from village houses), hit golem, retreat, pillar 3 up, fight from top); MINE: scans ±4 incl. up/down/diagonals for ores and digs them; covers lava next to it with cobble/dirt; steps away from falling gravel/sand and breaks it if buried; bridges 1-block gaps slowly (place block in front) and jumps up 1-block steps.
- **L3:** +25% max HP; smelts ore in a furnace (finds or places one); keeps resources for own "desires" (hidden: random goal like `armor`, `netherite`, `sword`, `house` — not shown to player); chops a tree before mining to craft a crafting table, places it, breaks it after; shared memory between army pieces (claimed mine lanes / ore spots so two pieces never dig the same spot); sleep at night (SLEEP action, lies down, cute closed-eye animation `PieceAction.SLEEP`), wakes when player RMB or hurt.
- **L4:** enchants own armour/weapon (needs enchanting table nearby + lapis + XP points it collects from ores); builds simple redstone mechanisms (auto door with pressure plates at base); goes to the Nether (portal must exist) to mine ancient debris → netherite gear for itself or player; tool switching: shovel for dirt/sand/gravel, pickaxe for stone/ores, hoe makes farmland + plants seeds near water, sword to fight, axe for logs and a jump-attack; builds a «Дом переговоров» (negotiation hall) next to a Black castle and holds negotiations (scripted scene, random outcome: peace for N days / tribute / war), player only watches; mimics the owner's movement pattern (records last 200 player steps, replays the "style": sprint/jump/sneak) to surprise; White Knight gets an L-jump (leaps 2+1 blocks).
- **L5:** builds a whole city on command (button «Построить город» in King menu, area cleared, houses, smithy, farm, guards), spawns ChessCitizen residents; city upgrades in King menu (better houses, smithy → forge, more farms, more guards); automatic raids on villages/castles on their own (once per in-game day max) and capture black pieces as prisoners (`prisoner` tag, follow army, kept in city jail).

## §61 Bugs / extras
- Houses must never be built outside the castle territory box (findHouseSite: site must be inside `rebuildBox`/territory box when the base is a captured castle).
- «Расширить замок»: Base menu button, costs ivory bricks; extends the castle territory box by 8 blocks each side and builds an outer wall ring.

## §62 Countries
- Every territory owner is a «страна»: White (player), Black castles, outposts, villages each get a flag/banner block (`thechesspeadoor:country_flag` block, colour by owner) placed at structure centre on generation/capture.
- King menu «Карта» page: top-down map (128×128 px, sampled via MapColor around the king, radius 512) with white markers for own territories and black/grey markers for others; legend.

## §63 Assets (Texture Agent)
- Item `room_divider` (+ bound variant), `country_flag` block (white/black/grey variants via blockstate `owner`), GUI `textures/gui/king_pages.png` (256×200: tabs «Армия/Комнаты/Интеллект/Карта/Город» at top y=4 h=14, list area (12,24,110,150), detail area (130,24,114,150), buttons row y=178), intellect level icons `textures/gui/intellect_1..5.png` (16×16), SLEEP pose + closed-eye texture overlay for white pieces, prisoner shackles layer for black pieces, negotiation hall can use vanilla blocks. Render `PieceAction.SLEEP` (lying, eyes closed, slow breathing), knight L-jump pose.
