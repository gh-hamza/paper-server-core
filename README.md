# Paper Server Core

**A lightweight core plugin for Paper servers – permissions, chat, tablist, scoreboard and player tags in one place.**

![Java](https://img.shields.io/badge/Java-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white)
![Paper](https://img.shields.io/badge/Paper-1.21-0A84FF?style=for-the-badge)
![License](https://img.shields.io/badge/License-MIT-3D3929?style=for-the-badge)

<br />

## Features

- **Permissions** – simple group system with a custom group-update event
- **Chat** – formatted chat with group prefixes
- **Tablist** – custom header, footer and sorted player names
- **Scoreboard** – sidebar with live player info
- **Player tags** – prefixes above player heads
- **Random teleport** – `/rtp` to a safe random location
- **Anti-tab** – hides server commands from tab completion
- **Login listener** – join and quit handling

<br />

## Building

```bash
mvn package
```

Copy the jar from `target/` into your server's `plugins/` folder.

<br />

## License

Released under the [MIT License](LICENSE).
