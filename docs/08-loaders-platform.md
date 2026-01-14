# 08 — Loaders / Platform (Architectury)

## Fabric
- Entrypoint: `fabric/src/main/java/com/goodbird/player2npc/fabric/Player2NPCFabric.java`
  - appelle `Player2NPC.onInitialize()`.
- Entrypoint client: `fabric/src/main/java/com/goodbird/player2npc/fabric/client/Player2NPCFabricClient.java`
  - appelle `Player2NPCClient.onInitializeClient()`.
  - enregistre l’écran de menu: `MenuRegistry.registerScreenFactory(Player2NPCMenus.AUTOMATONE_INVENTORY, AutomatoneInventoryScreen::new)`

## NeoForge
- Entrypoint: `neoforge/src/main/java/com/goodbird/player2npc/forge/Player2NPCForge.java`
  - appelle `Player2NPC.onInitialize()`
  - si env client: appelle `Player2NPCClient.onInitializeClient()`
  - enregistre l’écran de menu via `RegisterMenuScreensEvent`

## Common
- `Player2NPC` et `Player2NPCClient` contiennent la majorité de la logique.

## Observations
- Le code common est issu d’un `.class` décompilé (header FernFlower). Ça peut expliquer un style “javac-decompile” et des noms de variables/structure un peu mécaniques.
