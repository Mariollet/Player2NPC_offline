# 05 — Entité `AutomatoneEntity`

Fichier: `common/src/main/java/com/goodbird/player2npc/companion/AutomatoneEntity.java`

## Rôle
Entité “player-like” pilotable via PlayerEngine.

## Interfaces PlayerEngine
- `IAutomatone`
- `IInventoryProvider`
- `IInteractionManagerProvider`
- `IHungerManagerProvider`

## Champs majeurs
- `LivingEntityInteractionManager manager`
- `LivingEntityInventory inventory`
- `LivingEntityHungerManager hungerManager`
- `PlayerEngineController controller`
- `templateId` (String)
- `ResourceLocation textureLocation`
- `Vec3 lastVelocity`

## Constante
- `PLAYER2_GAME_ID = "player2npc"`

## Construction
- Constructeur vanilla (type+level): init managers.
- Constructeur custom (level+template+owner):
  - `setTemplateId(templateId)`
  - `init()`
  - `controller.setOwner(owner)`

## init()
- Initialise managers et inventaire.
- Si serveur et `templateId != null`:
  - reconstruit le DTO “Character” attendu par PlayerEngine depuis le template local (via `PlayerEngineCompat`)
  - crée `controller = PlayerEngineCompat.createController(IBaritone.KEY.get(this), template, PLAYER2_GAME_ID)`

## NBT
- `addAdditionalSaveData`:
  - `head_yaw`
  - inventaire + selected slot
  - `templateId`
- `readAdditionalSaveData`:
  - restaure inventaire/slot
  - restaure `templateId`
  - recrée le controller

## Tick
- `tick()`:
  - `lastVelocity = getDeltaMovement()`
  - `manager.update()`
  - `inventory.updateItems()`
  - `controller.serverTick()` si serveur (protégé pour éviter crash serveur en cas d'exception PlayerEngine)
  - `hungerManager.update(this)`

## Pickup items
- `pickupItems()` si gamerule mobGriefing true:
  - scan cube 3x3x3
  - insert dans inventaire

## Mort
- `die()`:
  - notifie owner
  - respawn immédiat près du joueur via `CompanionManager.spawnCompanion(templateId)`

## Spawn packet
- `getAddEntityPacket(ServerEntity)` → `AutomatonSpawnPacket.create(...)`

## Interaction: inventaire NPC
- Clic droit (serveur): `interact(...)` ouvre un menu étendu via `MenuRegistry.openExtendedMenu`.
- Menu: `AutomatoneInventoryMenu` (inventaire NPC + armor + offhand + inventaire joueur).
- UI client: `AutomatoneInventoryScreen` (registré par loader).
