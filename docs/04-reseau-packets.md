# 04 — Réseau / Packets

## IDs
Définis dans `Player2NPC`:
- S2C: `player2npc:spawn_automatone`
- S2C: `player2npc:stats_automatone`
- C2S: `player2npc:request_spawn_automatone`
- C2S: `player2npc:request_despawn_automatone`
- C2S: `player2npc:request_control_automatone`
- C2S: `player2npc:request_stats_automatone`

## C2S: `AutomatoneSpawnRequestPacket`
Fichier: `common/src/main/java/com/goodbird/player2npc/network/AutomatoneSpawnRequestPacket.java`

- Payload: `templateId` (String)
- Handler:
  - log le templateId
  - exécute sur thread serveur: `CompanionManager.get(player).ensureCompanionExists(templateId)`

## C2S: `AutomatoneDespawnRequestPacket`
Fichier: `common/src/main/java/com/goodbird/player2npc/network/AutomatoneDespawnRequestPacket.java`

- Payload: `templateId` (String)
- Handler:
  - `CompanionManager.get(player).dismissCompanion(templateId)`

## C2S: `AutomatoneControlRequestPacket`
Fichier: `common/src/main/java/com/goodbird/player2npc/network/AutomatoneControlRequestPacket.java`

- Payload: `templateId` + enum contrôle (follow/wait/...)
- Handler:
  - retrouve le compagnon actif pour ce template
  - exécute une commande PlayerEngine (pas d’IA custom/pathfinding côté mod)

## C2S: `AutomatoneStatsRequestPacket`
Fichier: `common/src/main/java/com/goodbird/player2npc/network/AutomatoneStatsRequestPacket.java`

- Payload: `templateId` (String)
- Handler:
  - retrouve le compagnon actif
  - calcule un snapshot (spawned/hp/armor/hunger + dimension/pos)
  - renvoie une réponse S2C `stats_automatone`

## S2C: `AutomatoneStatsResponsePacket`
Fichier: `common/src/main/java/com/goodbird/player2npc/network/AutomatoneStatsResponsePacket.java`

- Payload: snapshot stats + position + dimension
- Handler client:
  - stocke un snapshot côté client dans `ClientNpcStatsCache`

## S2C: `AutomatonSpawnPacket`
Fichier: `common/src/main/java/com/goodbird/player2npc/network/AutomatonSpawnPacket.java`

But: le client doit construire une `AutomatoneEntity` avec des champs custom (templateId + inventaire).

- Champs:
  - `id`, `uuid`
  - `pos` (3 doubles)
  - `velocity` (3 shorts: clamp 3.9 * 8000)
  - `pitch`, `yaw` (bytes)
  - `templateId` (String)
  - `inventory` (NBT list sous clé `inv`)

- Particularité:
  - côté client, `LivingEntityInventory.player` est patché pour pointer sur la nouvelle entité.
