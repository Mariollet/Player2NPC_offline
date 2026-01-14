# Player2NPC (offline/local-first fork)

[![Powered by PlayerEngine](https://img.shields.io/badge/Powered%20by-PlayerEngine-orange)](https://github.com/Goodbird-git/PlayerEngine)

This repository is a fork of **Player2NPC by Goodbird**.

Target loader/version: **NeoForge 1.21.1**.

This fork focuses on a practical **offline/local-first** companion workflow:
- companions come from **local templates** (no remote character listing)
- companions are spawned as **server-side entities**
- companions are controlled via **explicit commands/modes** (`/npc ...`), with UI shortcuts

## Gameplay / How to use

- Press **H** to open the companion selection screen.
- Click a template to open the details screen.
- Use **Summon / Despawn**.
- Use simple modes like **Follow / Wait**.
- **Right-click a companion** in-world to open their inventory.

## Commands

Core:
- `/npc list`
- `/npc summon <templateId>`
- `/npc despawn <templateId>`
- `/npc follow <templateId>`
- `/npc wait <templateId>`

PlayerEngine passthrough (best-effort helpers):
- `/npc pe list <templateId>`
- `/npc pe run <templateId> <command> [args...]`

## What changed in this fork (high-level)

- Local templates (`NpcTemplate`) replace any remote character listing.
- Network payloads and persistence use a stable `templateId`.
- Adds a companion inventory container/screen on right-click.

## Dev

Run NeoForge 1.21.1 client:

`./gradlew neoforge:runClient`

## Credits

- **Goodbird** — original Player2NPC mod and the PlayerEngine-based concept.
- PlayerEngine / Baritone — underlying agent/controller and navigation foundation.