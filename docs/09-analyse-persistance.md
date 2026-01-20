# Analyse du système de persistance des NPCs

## ✅ État actuel : Système fonctionnel

Le système de persistance est maintenant **fonctionnel et stable**. Les problèmes initialement identifiés ont été résolus :

- ✅ **Aucun blocage** lors du rechargement du monde
- ✅ **NPCs correctement liés** au joueur après reload
- ✅ **Inventaire persistant** : se restaure correctement après reload
- ✅ **Position et mode** (follow/wait) sauvegardés et restaurés
- ✅ **Code propre** : refactorisé, simplifié et maintenable

## 🎯 Architecture actuelle

Le système utilise une **approche hybride** :

1. **Mode Reset (`RESET_NPCS_ON_LOAD = true`)** : Les NPCs sont supprimés au reload et automatiquement re-spawnés avec leurs données sauvegardées (position, mode, inventaire)
2. **Persistance standard Minecraft** : `AutomatoneEntity.addAdditionalSaveData()` / `readAdditionalSaveData()` pour les données d'entité (templateId, ownerUUID)
3. **Cache de persistance léger** : `companionStates` (dans le NBT du joueur) pour position, mode et inventaire (utilisé pour l'auto-resummon)

## 📋 Historique des problèmes et solutions

### Problèmes initialement identifiés

### 1. Problème initial : Respawn au lieu de reload ❌ → Résolu ✅

**Problème :** Le code supprimait les NPCs chargés par Minecraft et les re-spawnait, causant des blocages et une perte de données.

**Solution actuelle :** En mode reset, les NPCs sont supprimés au chargement et automatiquement re-spawnés via `summonAllCompanionsAsync()` avec leurs données sauvegardées dans `companionStates`.

### 2. Problème : PlayerEngine n'était pas conçu pour la persistance ❌ → Contourné ✅

**Constat :** Le controller PlayerEngine doit être créé dynamiquement (pas dans le constructeur) pour éviter les blocages lors du chargement du monde.

**Solution actuelle :** Le controller est créé à la demande via `ensureController()` appelé après le spawn, et créé dans `tick()` avec un délai pour les entités chargées par Minecraft.

### 3. Problème : Inventaire non persistant ❌ → Résolu ✅

**Problème initial :** L'inventaire n'était pas correctement restauré après reload.

**Solution actuelle :**
- **Snapshot** : Utilise `ItemStack.save(provider)` (API 1.21.1 registry-aware) pour créer un NBT complet avec `id` et `count`
- **Defensive copy** : Mixin `LivingEntityInventoryDebugMixin` force une copie défensive des `ItemStack` pour éviter les mutations externes
- **Restauration** : `restoreCompanionInventory()` utilise `ItemStack.parseOptional()` pour charger les items depuis le NBT sauvegardé

## 🏗️ Architecture actuelle : Système hybride

### Principe

Le système utilise une **approche hybride** qui combine :
1. **Persistance standard Minecraft** : `AutomatoneEntity.addAdditionalSaveData()` / `readAdditionalSaveData()` pour `templateId` et `ownerUUID`
2. **Cache léger dans le NBT du joueur** : `companionStates` pour position, mode et inventaire (utilisé pour l'auto-resummon en mode reset)
3. **Mode Reset** : `RESET_NPCS_ON_LOAD = true` supprime les NPCs au reload et les re-spawn automatiquement après 5 ticks

### Données persistées

**Dans `AutomatoneEntity` (NBT de l'entité) :**
- `templateId` (String) - Identifiant du template NPC
- `OwnerUUID` (UUID) - UUID du joueur propriétaire
- Position, rotation, dimension (automatique via `super`)

**Dans `companionStates` (NBT du joueur) :**
- `x`, `y`, `z` (Double) - Position du NPC
- `yaw`, `pitch` (Float) - Rotation du NPC
- `mode` (String) - Mode actuel ("follow", "wait", etc.)
- `Inventory` (ListTag) - Snapshot de l'inventaire (format `{Slot:X, id:Y, count:Z}`)
- `SelectedItemSlot` (Int) - Slot sélectionné

### Flux de persistance

**Sauvegarde :**
1. **Autosave périodique** : `CompanionManager.serverTick()` sauvegarde `companionStates` toutes les 200 ticks (~10s)
2. **Sauvegarde à la déconnexion** : `PLAYER_QUIT` événement → `saveCompanionStatesToNbtNow()`
3. **Sauvegarde à la fermeture du menu** : `AutomatoneInventoryMenu.removed()` → `saveCompanionStatesToNbtNow()`
4. **Minecraft sauvegarde automatiquement** : `AutomatoneEntity.addAdditionalSaveData()` lors de la sauvegarde du monde

**Chargement (mode reset) :**
1. **Au chargement du monde** : `SERVER_POST` supprime tous les `AutomatoneEntity` existants
2. **Au join du joueur** : `PLAYER_JOIN` appelle `summonAllCompanionsAsync()` (délai 5 ticks)
3. **Au spawn** : `spawnCompanion()` lit `companionStates` et appelle `restoreCompanionInventory()` pour restaurer l'inventaire

## 🔧 Implémentation actuelle

### 1. Sauvegarde de l'inventaire

**Méthode : `CompanionManager.updateCompanionStatesFromWorld()`**

```java
// Utilise ItemStack.save(provider) pour créer un NBT complet avec "id" et "count"
HolderLookup.Provider provider = this._player.level().registryAccess();
ListTag inv = new ListTag();
for (int slot = 0; slot < size; slot++) {
    ItemStack stack = companion.inventory.getItem(slot);
    if (stack != null && !stack.isEmpty()) {
        CompoundTag entry = (CompoundTag) stack.save(provider);
        entry.putByte("Slot", (byte) slot);
        if (entry.contains("id")) {
            inv.add(entry);
        }
    }
}
prev.put("Inventory", inv);
```

**Points clés :**
- Utilise l'API 1.21.1 registry-aware `ItemStack.save()` pour garantir la présence de `id`
- Ajoute manuellement le `Slot` pour correspondre au format attendu par `readNbt()`

### 2. Restauration de l'inventaire

**Méthode : `CompanionManager.restoreCompanionInventory()`** (anciennement `applySavedInventoryState()`)

```java
ListTag inventoryList = state.getList("Inventory", 10);
HolderLookup.Provider provider = this._player.level().registryAccess();
for (int i = 0; i < inventoryList.size(); i++) {
    CompoundTag entry = inventoryList.getCompound(i);
    int slot = (entry.getByte("Slot") & 255);
    CompoundTag itemData = entry.copy();
    itemData.remove("Slot");
    ItemStack stack = ItemStack.parseOptional(provider, itemData);
    if (slot >= 0 && slot < companion.inventory.getContainerSize()) {
        companion.inventory.setItem(slot, stack);
    }
}
```

**Points clés :**
- Utilise `ItemStack.parseOptional()` pour parser le NBT en `ItemStack`
- Supprime `Slot` du NBT avant parsing (le slot est passé séparément)

### 3. Defensive copy pour éviter les mutations

**Mixin : `LivingEntityInventoryDebugMixin`**

```java
@Redirect(method = "setItem", at = @At(value = "INVOKE", 
    target = "Lnet/minecraft/core/NonNullList;set(ILjava/lang/Object;)Ljava/lang/Object;"))
private Object player2npc_defensiveCopySet(NonNullList<ItemStack> list, int index, Object stackObj) {
    ItemStack stack = (ItemStack) stackObj;
    if (this.player instanceof AutomatoneEntity) {
        if (stack != null && !stack.isEmpty()) {
            stack = stack.copy(); // Defensive copy pour éviter les mutations externes
        }
    }
    return list.set(index, stack);
}
```

**Pourquoi :** PlayerEngine stocke les références `ItemStack` directement. Les opérations de transfert de containers peuvent muter ces références après `setItem()`, corrompant l'inventaire du NPC.

### 4. Auto-resummon en mode reset

**Flux :**
1. `PLAYER_JOIN` → `summonAllCompanionsAsync()` (délai 5 ticks)
2. `spawnCompanion()` lit `companionStates` et restaure position/mode/inventaire
3. `restoreCompanionInventory()` restaure l'inventaire depuis `companionStates`

## ✅ État d'implémentation

### Phase 1 : Supprimer le respawn ✅ COMPLÉTÉ
- `CompanionManager.ensureCompanionExists()` utilise maintenant l'entité existante ou spawn une nouvelle si absente

### Phase 2 : Simplifier le chargement ✅ COMPLÉTÉ
- L'inventaire est restauré directement via `restoreCompanionInventory()` depuis `companionStates`
- Pas de chargement différé, pas de `pendingInventoryNbt`

### Phase 3 : Améliorer la création du controller ✅ COMPLÉTÉ
- Le controller est créé à la demande via `ensureController()` après le spawn
- Pour les entités chargées par Minecraft, création dans `tick()` avec délai

### Phase 4 : Nettoyer le code ✅ COMPLÉTÉ
- Supprimé `pendingInventoryNbt`, `ticksSinceWorldLoad`
- Logs de debug réduits
- Méthodes renommées (`applySavedInventoryState` → `restoreCompanionInventory`)
- Code simplifié et maintenable

## 📚 Références techniques

- **Minecraft Entity Persistence** : `Entity.saveWithoutId()`, `Entity.load()`, `addAdditionalSaveData()`, `readAdditionalSaveData()`
- **Minecraft 1.21.1 ItemStack API** : `ItemStack.save(HolderLookup.Provider)`, `ItemStack.parseOptional(HolderLookup.Provider, CompoundTag)`
- **NeoForge Events** : `TickEvent.SERVER_POST`, `TickEvent.PLAYER_POST`, `PlayerEvent.PLAYER_LOGGED_OUT`
- **PlayerEngine** : `LivingEntityInventory`, `PlayerEngineController`, `LivingEntityInventory.setItem()`

## 📝 Notes importantes

### Pourquoi utiliser `companionStates` au lieu de la persistance standard ?

En mode reset (`RESET_NPCS_ON_LOAD = true`), les NPCs sont supprimés au chargement et re-spawnés automatiquement. Comme ils sont supprimés, leurs données NBT ne sont pas lues. `companionStates` permet de conserver ces données dans le NBT du joueur pour les restaurer lors du re-spawn.

### Pourquoi `ItemStack.save(provider)` au lieu de `inventory.writeNbt()` ?

`LivingEntityInventory.writeNbt()` peut produire des tags incomplets (sans `id`) en 1.21.1. `ItemStack.save(provider)` garantit un NBT complet avec tous les champs requis (`id`, `count`, etc.).

### Pourquoi le defensive copy ?

PlayerEngine stocke les références `ItemStack` directement. Les opérations de transfert de containers peuvent muter ces références après `setItem()`. Le defensive copy garantit que l'inventaire du NPC ne peut pas être corrompu par des mutations externes.

## 🎯 Résumé

Le système de persistance est maintenant **stable et fonctionnel**. Tous les problèmes initiaux ont été résolus :
- ✅ Pas de blocages lors du reload
- ✅ NPCs correctement liés au joueur
- ✅ Inventaire persistant (position, mode aussi)
- ✅ Code propre et maintenable
