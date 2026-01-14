# 01 — Architecture

## Modules

### Common (logique partagée)
- Initialisation serveur: `com.goodbird.player2npc.Player2NPC`
- Initialisation client: `com.goodbird.player2npc.Player2NPCClient`
- Commandes: `com.goodbird.player2npc.commands.*` (root `/npc`)
- Entité compagnon: `com.goodbird.player2npc.companion.AutomatoneEntity`
- Manager par joueur: `com.goodbird.player2npc.companion.CompanionManager`
- Packets: `com.goodbird.player2npc.network.*`
- Templates locaux: `com.goodbird.player2npc.template.*`
- UI: `com.goodbird.player2npc.client.gui.*`
- Menus (inventaire NPC): `com.goodbird.player2npc.menu.*`
- Render/skins: `com.goodbird.player2npc.client.render.RenderAutomaton` + `com.goodbird.player2npc.client.util.*`
- Persistance server: mixin `EntityPersistentData` + interface `IEntityPersistentData`

### Plateformes
- Fabric appelle les init common.
- NeoForge appelle common et initialise aussi le client si environnement client.

## Dépendances “métier”

### PlayerEngine
- Tick global serveur: `PlayerEngineController.staticServerTick`
- Contrôleur entité: `PlayerEngineController` (un “cerveau” pour l’agent)

### DTO PlayerEngine (couplage résiduel)
- Le mod fonctionne **offline**: templates locaux + commandes manuelles.
- `PlayerEngineController` attend un DTO “Character” (record) au constructeur.
- Le mod reconstruit ce DTO localement à partir d’un `NpcTemplate` (via réflexion dans `PlayerEngineCompat`).
- Un mixin désactive le heartbeat PlayerEngine pour `clientId=player2npc`.

## Modèle de données effectif

### A) Identité compagnon
- Les compagnons sont indexés par **`templateId`** (string stable).
- Le `CompanionManager` maintient:
  - `_companionMap: Map<String, UUID>` (templateId → entity UUID)
  - `_despawnedCompanionData: Map<String, CompoundTag>` (état NBT “mis de côté” après despawn)

### B) Persistance
- La persistance est stockée sur le joueur via mixin `EntityPersistentData`:
  - clé NBT: `Player2NPC_persistantData`
  - sous-clés: `companions` et `despawnedCompanions`

### C) Rendu skin
- UI: télécharge et cache l’image via `ResourceDownloader`/`ImageDownloadAlt`, fallback Steve.
- World render: `RenderAutomaton` charge la texture à la première demande (`npc.textureLocation`).
