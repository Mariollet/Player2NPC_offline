# 07 — Persistance

## Client: hint (UI)
Fichier: `common/src/main/java/com/goodbird/player2npc/client/util/ClientPersistence.java`

- Stocke un petit NBT dans le dossier config via Architectury:
  - fichier: `config/player2NPC-client.dat`
  - clé: `uiHintShown` (boolean)
- Utilisé au join client pour afficher 1 seule fois le message d’aide (ouverture UI via la touche H).

## Serveur: companions par joueur
Fichiers:
- `common/src/main/java/com/goodbird/player2npc/mixins/IEntityPersistentData.java`
- `common/src/main/java/com/goodbird/player2npc/mixins/impl/EntityPersistentData.java`

### Comment ça marche
- Un mixin sur `Entity` ajoute un `CompoundTag CNPC_tag`.
- Sauvegarde:
  - injection sur `saveWithoutId` (TAIL)
  - écrit `Player2NPC_persistantData` si entité est un `LivingEntity`.
- Chargement:
  - injection sur `load` (TAIL)
  - restaure `CNPC_tag` depuis `Player2NPC_persistantData`.

### Données écrites par `CompanionManager`
- `companions`:
  - map `templateId → UUID`
- `despawnedCompanions`:
  - map `templateId → CompoundTag` (état complet `AutomatoneEntity`)

### Notes
- La persistance est attachée au joueur (ServerPlayer) via le mixin.
- Les compagnons despawnés ne sont pas détruits “logiquement”: ils sont sérialisés et re-spawn à la demande.
