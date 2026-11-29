# ACI 1.5.0 – ACI + ItemLock + Relic Altar in EINEM Plugin

Ein Plugin, eine JAR (`ACI-1.5.0.jar`). Enthalten:
- **ACI** (Custom-Items, Texturen, Crafting, Effekte, Shulker) – unveraendert aus 1.4.4
- **ItemLock** (`/lock`) – Items sperren (Stand RelicAltar 2.1.0)
- **Relic Altar + Sense** (`/relic`) – Altar, eigene Rezepte, Craft-Limits

Befehle: `/aci`, `/ci`, `/lock`, `/relic` (alle ausser `/ci` nur OP).

## Installation
1. In `plugins/` loeschen: alte `ACI-*.jar`, `ItemLock-*.jar`, `RelicAltar-*.jar`.
2. `ACI-1.5.0.jar` in `plugins/` legen.
3. Server starten. Die Ordner `plugins/ACI` (items.yml, config.yml) bleiben, neue Einstellungen
   (`altar:`, `sense:` ...) werden in die config.yml ergaenzt.
4. Alte Daten werden uebernommen: `plugins/ItemLock/locked.yml` (Sperrliste) automatisch;
   `plugins/RelicAltar/altar-recipes.yml` und `altars.yml` bitte nach `plugins/ACI/` kopieren.
5. Resourcepack: wie bisher ueber `resource-pack.url` und `sha1` in `plugins/ACI/config.yml`.

## Bauen
GitHub: alles hochladen (Ordner `.github` mit), Actions bauen `ACI-1.5.0.jar` (Release `build-N`).
Lokal: `mvn clean package` (Java 25).

## Hinweise
- ACI-Crafting-Rezepte werden entfernt (`block-aci-recipes: true`), ACI-Items gehen nur am Altar.
- Neu-Befehle: `/relics` (Rezeptbuch fuer alle), `/relic give scythe`.
- Altar-Block, Mythic-Zeiten, Sense-Schaden (`sense.smash-multiplier`) stehen in config.yml.
- ACI-Rezepte (im ACI-Menue erstellt) gelten NUR am Altar. Der Altar selbst nur in der Werkbank.
- Altar-Block: CHISELED_RESIN_BRICKS. Das Resourcepack v4 zeichnet diesen Block als 3D-Altar (blockstate override).
  Alte Altare (Polished Blackstone) werden automatisch umgewandelt. Altar-Item neu holen: /relic give altar
- `/aci altar`, `/aci lock`, `/aci relics`, `/aci give scythe|altar`, `/aci enchant <enchantment> [level]` (Sense: Schwert-, Axt- und Mace-Verzauberungen).
- Pack v5: neue Sense-Texturen (normal + verzaubert mit Leuchtschicht), 16 Schockwellen-Frames, GUI nur mit 9+1 Feldern.
- Sense = echte Mace (Smash-Schaden, Wind Burst, Density, Breach nativ) mit Schwert-Schaden/-Tempo (config sense.attack-*).
- Gesperrte Items werden aus Inventaren, Enderkisten und Kisten entfernt (config remove-locked-items).
- Altar und Scythe sind normale ACI-Items (ids `altar`, `scythe`): in /aci bearbeiten wie die Kristalle
  (Name, Textur, Lore, Effekte, Rezepte, Base item, Attribute, Get item). Rezepte vom Item `altar` gelten in der Werkbank,
  alle anderen ACI-Rezepte am Altar.
