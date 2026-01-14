# 06 — Render & Skins

## `RenderAutomaton` (world render)
Fichier: `common/src/main/java/com/goodbird/player2npc/client/render/RenderAutomaton.java`

- Renderer basé sur `PlayerModel`.
- Ajoute couches:
  - armor, item-in-hand, arrows, head, elytra, spin attack, bee stinger.

### Pose
- `setModelPose`:
  - gère spectator vs normal
  - gère crouch
  - calcule arm poses selon item/use action.

### Texture
- `getTextureLocation(AutomatoneEntity npc)`:
  - lazy-init `npc.textureLocation`
  - récupère file de cache + ResourceLocation depuis `ResourceDownloader`.
  - déclenche téléchargement (si texture non existante) via `ImageDownloadAlt`.
  - fallback: `DefaultPlayerSkin.getDefaultTexture()`.

### Animations / transforms
- `setupTransforms`:
  - gère fall flying avec rotation selon direction et vélocité interpolée.
  - gère swim.

## `SkinManager` (UI head)
Fichier: `common/src/main/java/com/goodbird/player2npc/client/util/SkinManager.java`

- `getSkinIdentifier(url)`:
  - si déjà présent dans le `TextureManager`: renvoie la ressource.
  - sinon: lance un download async et renvoie temporairement Steve.
- `renderSkinHead(...)`:
  - blit face (8,8)
  - puis overlay chapeau (40,8) en blend.

## Téléchargement & cache

### `ResourceDownloader`
Fichier: `common/src/main/java/com/goodbird/player2npc/client/util/ResourceDownloader.java`
- Empêche doublons via `active`.
- Exécute `ImageDownloadAlt.loadTextureFromServer()` dans un executor.
- Register texture sur thread client.

### `ImageDownloadAlt`
Fichier: `common/src/main/java/com/goodbird/player2npc/client/util/ImageDownloadAlt.java`
- Télécharge PNG si:
  - HTTP 2xx
  - `Content-Type == image/png`
  - taille <= 2MB (sauf singleplayer)
- `parseUserSkin`:
  - convertit 64x32 → 64x64 si `fix64`.
