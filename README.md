# Paper Server Core

**Schlankes Kern-Plugin für Paper-Server: Rechteverwaltung, Chat, Tablist, Scoreboard und Spieler-Tags an einem Ort.**

![Java](https://img.shields.io/badge/Java-21-7A2332?style=flat-square)
![Paper](https://img.shields.io/badge/Paper-1.21-26272B?style=flat-square)
![Maven](https://img.shields.io/badge/Build-Maven-26272B?style=flat-square)
![Lizenz](https://img.shields.io/badge/Lizenz-MIT-26272B?style=flat-square)

## Funktionen

| Modul | Beschreibung |
|:--|:--|
| **Rechteverwaltung** | Einfaches Gruppensystem mit eigenem Event bei Gruppenänderungen |
| **Chat** | Formatierter Chat mit Gruppenpräfixen |
| **Tablist** | Eigene Kopf- und Fußzeile, sortierte Spielernamen |
| **Scoreboard** | Seitenleiste mit Live-Informationen |
| **Spieler-Tags** | Präfixe über den Köpfen der Spieler |
| **Zufalls-Teleport** | `/rtp` an einen sicheren, zufälligen Ort |
| **Befehlsschutz** | Blendet Serverbefehle in der Tab-Vervollständigung aus |
| **Login-Verwaltung** | Behandlung von Betreten und Verlassen des Servers |

## Build

```bash
mvn package
```

Die JAR-Datei aus `target/` in den Ordner `plugins/` des Servers kopieren.

## Lizenz

Veröffentlicht unter der [MIT-Lizenz](LICENSE).

---

<sub>Entwickelt von Hamza ([gh-hamza](https://github.com/gh-hamza))</sub>
