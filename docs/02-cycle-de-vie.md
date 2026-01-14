# 02 — Cycle de vie (dataflow complet)

## A) Démarrage mod
- Fabric: `Player2NPCFabric.onInitialize()` → `Player2NPC.onInitialize()`
- NeoForge: `Player2NPCForge` appelle `Player2NPC.onInitialize()` puis `Player2NPCClient.onInitializeClient()` si client.

## B) Serveur: initialisation (`Player2NPC.onInitialize`)
1. Enregistre l’EntityType `AUTOMATONE` (mob catégorie CREATURE, taille PLAYER).
2. Enregistre les attributs (réutilise `Zombie.createAttributes`).
3. Enregistre receivers réseau C2S:
   - `request_spawn_automatone`
   - `request_despawn_automatone`
  - `request_control_automatone`
  - `request_stats_automatone`
4. Hook join/quit:
   - JOIN → `CompanionManager.get(player).summonAllCompanionsAsync()`
  - QUIT → `CompanionManager.remove(player)` (ne despawn pas automatiquement; persistance)
5. Tick:
   - `SERVER_POST` → `PlayerEngineController.staticServerTick`
   - `PLAYER_POST` → `CompanionManager.get(serverPlayer).serverTick()`

## C) Client: initialisation (`Player2NPCClient.onInitializeClient`)
1. Enregistre renderer entité: `RenderAutomaton`.
2. Enregistre receiver S2C spawn custom: `spawn_automatone` → `AutomatonSpawnPacket.handle`.
  - Enregistre receiver S2C stats: `stats_automatone` → `AutomatoneStatsResponsePacket.handle`.
3. Keybinds:
   - H: ouvre UI sélection
4. Join client:
   - Affiche un message de bienvenue + hint (persisté via `ClientPersistence`).

## D) UI: sélection de personnage
1. Le joueur appuie sur **H**.
2. `CharacterSelectionScreen.init()`:
  - charge les templates locaux: `NpcTemplateRegistry.all()`
  - initialise un panneau centré + liste scrollable.

## E) Summon / Despawn
- Dans `CharacterDetailScreen`:
  - Summon → tente `/npc summon <id>` puis fallback C2S `request_spawn_automatone` + `templateId`
  - Despawn → tente `/npc despawn <id>` puis fallback C2S `request_despawn_automatone` + `templateId`
  - Modes → `/npc follow|wait <id>` (ou packet control)

## F) Serveur: spawn
- `AutomatoneSpawnRequestPacket.handle`:
  - `CompanionManager.get(player).ensureCompanionExists(templateId)`
- `ensureCompanionExists`:
  - si une sauvegarde existe dans `_despawnedCompanionData`: restaure l’entité depuis NBT.
  - sinon si entité UUID existe et vivante: téléporte proche du joueur.
  - sinon: crée une nouvelle entité via `spawnCompanion(templateId)`.

## G) Serveur: despawn
- `AutomatoneDespawnRequestPacket.handle`:
  - `dismissCompanion(templateId)`
- `dismissCompanion`:
  - sérialise l’entité en NBT, le stocke dans `_despawnedCompanionData`, puis `discard()`.

## H) Sync client: spawn custom
- L’entité n’utilise pas le spawn vanilla:
  - `AutomatoneEntity.getAddEntityPacket(...)` → `AutomatonSpawnPacket.create(...)`
- `AutomatonSpawnPacket.handle` côté client:
  - instancie une `AutomatoneEntity` client-side
  - copie id/uuid/pos/vel/rot + `templateId` + inventaire
  - `world.addEntity(entity)`

## I) UI: inventaire du companion
- En jeu: clic droit sur une `AutomatoneEntity`.
- Serveur: `AutomatoneEntity.interact(...)` → ouvre un menu étendu (`AutomatoneInventoryMenu`).
- Client: écran `AutomatoneInventoryScreen` (registré par loader).
