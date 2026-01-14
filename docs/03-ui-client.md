# 03 — UI Client

## `CharacterSelectionScreen`
Fichier: `common/src/main/java/com/goodbird/player2npc/client/gui/CharacterSelectionScreen.java`

- Rôle: afficher la liste des templates locaux (`NpcTemplate`).
- Chargement:
  - `NpcTemplateRegistry.all()`
- Affichage:
  - "Loading..." tant que `isLoading`.
- Layout (style "details"):
  - panneau centré (fond + bordure)
  - liste scrollable (molette) de lignes cliquables
  - chaque ligne affiche: head (skin) + `shortName` + `templateId`
  - click → ouvre l’écran détails.

## `CharacterCardWidget`
Fichier: `common/src/main/java/com/goodbird/player2npc/client/gui/CharacterCardWidget.java`

- Statut: présent (legacy) mais **plus utilisé** par l’UI de sélection.
- Raison: la sélection est désormais rendue en liste/panneau pour éviter les soucis de rendu (texte flou) et rester cohérente avec `CharacterDetailScreen`.

## `CharacterDetailScreen`
Fichier: `common/src/main/java/com/goodbird/player2npc/client/gui/CharacterDetailScreen.java`

- Rôle: fiche template + actions.
- Boutons:
  - Summon: privilégie l’exécution de `/npc summon <templateId>`; fallback C2S `request_spawn_automatone` (payload `templateId`).
  - Despawn: privilégie `/npc despawn <templateId>`; fallback C2S `request_despawn_automatone`.
  - Modes: `Follow`, `Wait` via `/npc ...` ou packet de contrôle.
  - Back: retourne sur l’écran parent.
- Rendu:
  - nom complet (nom du template)
  - head skin (96px)
  - description wrappée sur 200px.

## `AutomatoneInventoryScreen`
Fichier: `common/src/main/java/com/goodbird/player2npc/client/gui/AutomatoneInventoryScreen.java`

- Rôle: UI container pour l’inventaire du companion (clic droit sur l’entité).
- Type: `AbstractContainerScreen<AutomatoneInventoryMenu>`.
- Remarque: l’enregistrement du screen factory est loader-specific:
  - Fabric: `MenuRegistry.registerScreenFactory(...)`
  - NeoForge: `RegisterMenuScreensEvent`
