# Player2NPC (fork) — Documentation interne

## Sommaire
- [01-architecture.md](01-architecture.md)
- [02-cycle-de-vie.md](02-cycle-de-vie.md)
- [03-ui-client.md](03-ui-client.md)
- [04-reseau-packets.md](04-reseau-packets.md)
- [05-entite-automatone.md](05-entite-automatone.md)
- [06-render-skins.md](06-render-skins.md)
- [07-persistance.md](07-persistance.md)
- [08-loaders-platform.md](08-loaders-platform.md)

## Points d’entrée (code)
- Common (serveur): `common/src/main/java/com/goodbird/player2npc/Player2NPC.java`
- Common (client): `common/src/main/java/com/goodbird/player2npc/Player2NPCClient.java`
- Fabric: `fabric/src/main/java/com/goodbird/player2npc/fabric/Player2NPCFabric.java`
- Fabric client: `fabric/src/main/java/com/goodbird/player2npc/fabric/client/Player2NPCFabricClient.java`
- NeoForge: `neoforge/src/main/java/com/goodbird/player2npc/forge/Player2NPCForge.java`

## Résumé 10 secondes
- **Client**: touche **H** → UI de sélection de companion (templates locaux) → écran détails → **Summon/Despawn** + modes.
- **Contrôle**: prioritairement via commandes serveur `/npc ...` (solo + multi), avec fallback packets C2S si nécessaire.
- **Persistance**: côté serveur par joueur, via `templateId` (pas de listing distant).
- **PlayerEngine**: utilisé pour exécuter `follow/wait/...`, mais sans heartbeat/auth (mixin de blocage).
