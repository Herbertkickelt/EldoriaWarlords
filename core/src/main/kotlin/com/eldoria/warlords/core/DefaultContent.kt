package com.eldoria.warlords.core

/**
 * Eingebettetes Standard-Content-Pack.
 * Die Content-KI kann es per CONTENT_PROMPT.md erweitern – dieselben IDs,
 * zusätzliche Fraktionen, Helden, Missionen und Kampagnen.
 */
val DEFAULT_CONTENT_JSON = """
{
  "packId": "eldoria-base",
  "name": "Eldoria Basis-Pack",
  "version": 1,
  "factions": [
    {
      "id": "sonnenbund",
      "name": "Sonnenbund",
      "description": "Ritterliche Orden der letzten Lichtfesten. Stolz, diszipliniert, unbeugsam.",
      "moraleBonus": 1,
      "luckBonus": 0
    },
    {
      "id": "aschenpakt",
      "name": "Aschenpakt",
      "description": "Geschmiedet aus dem Splitterfall: Dämonenlorden, die Asche und Seele gleich preisen. Passiv: +15% Nahkampfschaden.",
      "moraleBonus": 0,
      "luckBonus": 0,
      "passives": ["melee_master"]
    }
  ],
  "creatures": [
    {
      "id": "sun_militia",
      "name": "Milizsoldat",
      "factionId": "sonnenbund",
      "tier": 1,
      "cost": {
        "GOLD": 30
      },
      "attack": 2,
      "defense": 3,
      "damageMin": 1,
      "damageMax": 2,
      "hp": 8,
      "speed": 4,
      "initiative": 6,
      "upgradesTo": "sun_legionnaire",
      "growth": 14,
      "traits": [],
      "description": "Landwehr mit Spieß und Schild."
    },
    {
      "id": "sun_archer",
      "name": "Bogenschütze",
      "factionId": "sonnenbund",
      "tier": 2,
      "cost": {
        "GOLD": 70
      },
      "attack": 4,
      "defense": 4,
      "damageMin": 3,
      "damageMax": 4,
      "hp": 10,
      "speed": 4,
      "initiative": 7,
      "shots": 12,
      "upgradesTo": "sun_marksman",
      "growth": 9,
      "traits": [
        "shooter"
      ],
      "description": "Langbogenschützen der Lichtwacht."
    },
    {
      "id": "sun_griffin_rider",
      "name": "Greifenreiter",
      "factionId": "sonnenbund",
      "tier": 3,
      "cost": {
        "GOLD": 240,
        "CRYSTAL": 1
      },
      "attack": 9,
      "defense": 8,
      "damageMin": 6,
      "damageMax": 9,
      "hp": 32,
      "speed": 6,
      "initiative": 9,
      "upgradesTo": "sun_royal_griffin",
      "growth": 5,
      "traits": [
        "flying"
      ],
      "description": "Reiter auf gezähmten Greifen – stürzen aus der Sonne."
    },
    {
      "id": "sun_paladin",
      "name": "Paladin",
      "factionId": "sonnenbund",
      "tier": 4,
      "cost": {
        "GOLD": 700,
        "ORE": 3
      },
      "attack": 15,
      "defense": 15,
      "damageMin": 14,
      "damageMax": 22,
      "hp": 85,
      "speed": 5,
      "initiative": 10,
      "growth": 3,
      "traits": [],
      "abilities": ["heal_self"],
      "description": "Geweihte Ritter, deren Zorn Ordnung schafft."
    },
    {
      "id": "sun_archangel",
      "name": "Erzengel",
      "factionId": "sonnenbund",
      "tier": 5,
      "cost": {
        "GOLD": 2200,
        "CRYSTAL": 8
      },
      "attack": 26,
      "defense": 24,
      "damageMin": 42,
      "damageMax": 60,
      "hp": 190,
      "speed": 7,
      "initiative": 11,
      "growth": 2,
      "traits": [
        "flying"
      ],
      "description": "Boten der Ersten Sonne. Ein Flügelschlag – und Schlachtenreihen brechen."
    },
    {
      "id": "sun_legionnaire",
      "name": "Legionär",
      "factionId": "sonnenbund",
      "tier": 1,
      "cost": {
        "GOLD": 45
      },
      "attack": 3,
      "defense": 4,
      "damageMin": 1,
      "damageMax": 3,
      "hp": 10,
      "speed": 4,
      "initiative": 6,
      "growth": 0,
      "traits": [],
      "description": "Professionelle Linieninfanterie des Ordens."
    },
    {
      "id": "sun_marksman",
      "name": "Meisterschütze",
      "factionId": "sonnenbund",
      "tier": 2,
      "cost": {
        "GOLD": 110
      },
      "attack": 6,
      "defense": 4,
      "damageMin": 3,
      "damageMax": 5,
      "hp": 12,
      "speed": 4,
      "initiative": 8,
      "shots": 16,
      "growth": 0,
      "traits": [
        "shooter"
      ],
      "description": "Trifft auf hundert Schritte die Münze."
    },
    {
      "id": "sun_royal_griffin",
      "name": "Königsgrif",
      "factionId": "sonnenbund",
      "tier": 3,
      "cost": {
        "GOLD": 320,
        "CRYSTAL": 1
      },
      "attack": 12,
      "defense": 10,
      "damageMin": 8,
      "damageMax": 11,
      "hp": 38,
      "speed": 7,
      "initiative": 10,
      "growth": 0,
      "traits": [
        "flying"
      ],
      "description": "Der Stolz der königlichen Voliere."
    },
    {
      "id": "ash_imp",
      "name": "Teufelsbrut",
      "factionId": "aschenpakt",
      "tier": 1,
      "cost": {
        "GOLD": 25
      },
      "attack": 4,
      "defense": 1,
      "damageMin": 1,
      "damageMax": 3,
      "hp": 8,
      "speed": 5,
      "initiative": 8,
      "upgradesTo": "ash_familiar",
      "growth": 16,
      "traits": [],
      "description": "Kleine Stachelteufel in Schwärmen."
    },
    {
      "id": "ash_sulfurblade",
      "name": "Schwefelklinge",
      "factionId": "aschenpakt",
      "tier": 2,
      "cost": {
        "GOLD": 90
      },
      "attack": 7,
      "defense": 4,
      "damageMin": 4,
      "damageMax": 6,
      "hp": 17,
      "speed": 4,
      "initiative": 7,
      "upgradesTo": "ash_blade_master",
      "growth": 9,
      "traits": [],
      "description": "Krieger mit glimmenden Klingen."
    },
    {
      "id": "ash_hound",
      "name": "Höllenhund",
      "factionId": "aschenpakt",
      "tier": 3,
      "cost": {
        "GOLD": 230,
        "GEMS": 2
      },
      "attack": 11,
      "defense": 5,
      "damageMin": 5,
      "damageMax": 9,
      "hp": 30,
      "speed": 7,
      "initiative": 10,
      "upgradesTo": "ash_cerberus",
      "growth": 5,
      "traits": [
        "flying"
      ],
      "description": "Flammenschattende Hetztiere, die Mauern vergessen."
    },
    {
      "id": "ash_succubus",
      "name": "Sukkubus",
      "factionId": "aschenpakt",
      "tier": 4,
      "cost": {
        "GOLD": 650,
        "GEMS": 4
      },
      "attack": 14,
      "defense": 12,
      "damageMin": 13,
      "damageMax": 18,
      "hp": 70,
      "speed": 5,
      "initiative": 9,
      "shots": 16,
      "growth": 3,
      "traits": [
        "shooter"
      ],
      "description": "Verführerin mit Peitsche aus Glut."
    },
    {
      "id": "ash_pitlord",
      "name": "Grubenfürst",
      "factionId": "aschenpakt",
      "tier": 5,
      "cost": {
        "GOLD": 2400,
        "GEMS": 10,
        "AETHER": 5
      },
      "attack": 28,
      "defense": 22,
      "damageMin": 45,
      "damageMax": 62,
      "hp": 180,
      "speed": 6,
      "initiative": 11,
      "growth": 2,
      "traits": [],
      "abilities": ["breaks_shields"],
      "description": "Herr eines Feuergrabens, dem der Riss gehorcht – zerschmettert Schutzzauber."
    },
    {
      "id": "ash_familiar",
      "name": "Vertrauter",
      "factionId": "aschenpakt",
      "tier": 1,
      "cost": {
        "GOLD": 40
      },
      "attack": 4,
      "defense": 2,
      "damageMin": 2,
      "damageMax": 3,
      "hp": 8,
      "speed": 5,
      "initiative": 9,
      "growth": 0,
      "traits": [],
      "description": "Kleine flinke Quälgeister."
    },
    {
      "id": "ash_blade_master",
      "name": "Klingenmeister",
      "factionId": "aschenpakt",
      "tier": 2,
      "cost": {
        "GOLD": 130
      },
      "attack": 9,
      "defense": 5,
      "damageMin": 4,
      "damageMax": 6,
      "hp": 16,
      "speed": 4,
      "initiative": 8,
      "growth": 0,
      "traits": [],
      "description": "Seine Klinge hat nie Asche gefühlt."
    },
    {
      "id": "ash_cerberus",
      "name": "Zerberus",
      "factionId": "aschenpakt",
      "tier": 3,
      "cost": {
        "GOLD": 280,
        "GEMS": 2
      },
      "attack": 13,
      "defense": 6,
      "damageMin": 6,
      "damageMax": 10,
      "hp": 30,
      "speed": 8,
      "initiative": 11,
      "growth": 0,
      "traits": [
        "flying"
      ],
      "description": "Drei Köpfe, keine Gnade, ein Hund."
    },
    {
      "id": "n_wolf",
      "name": "Wolf",
      "factionId": "neutral",
      "tier": 2,
      "attack": 6,
      "defense": 3,
      "damageMin": 3,
      "damageMax": 5,
      "hp": 15,
      "speed": 6,
      "initiative": 9,
      "growth": 0,
      "traits": [],
      "description": "Raubtier der Vorlande."
    },
    {
      "id": "n_ogre",
      "name": "Oger",
      "factionId": "neutral",
      "tier": 4,
      "attack": 13,
      "defense": 9,
      "damageMin": 10,
      "damageMax": 16,
      "hp": 65,
      "speed": 4,
      "initiative": 6,
      "growth": 0,
      "traits": [],
      "description": "Prügelriese mit Baumstamm."
    },
    {
      "id": "n_stonegiant",
      "name": "Steinriese",
      "factionId": "neutral",
      "tier": 5,
      "attack": 22,
      "defense": 20,
      "damageMin": 34,
      "damageMax": 50,
      "hp": 170,
      "speed": 4,
      "initiative": 8,
      "growth": 0,
      "traits": [],
      "abilities": ["stun_target"],
      "description": "Wächter der Berge seit dem Splitterfall – ihr Hammerschlag betäubt."
    },
    {
      "id": "n_ancient_warden",
      "name": "Uralter Wächter",
      "factionId": "neutral",
      "tier": 6,
      "cost": {
        "GOLD": 5000
      },
      "attack": 25,
      "defense": 24,
      "damageMin": 80,
      "damageMax": 120,
      "hp": 400,
      "speed": 4,
      "initiative": 10,
      "growth": 0,
      "traits": [],
      "abilities": ["poison_dot", "stun_target"],
      "description": "Ein Relikt des Splitterfalls: regeneriert, sein Groll erschüttert die Reihen, sein Atem vergiftet."
    },
    {
      "id": "war_ballista",
      "name": "Balliste",
      "factionId": "war",
      "tier": 0,
      "attack": 10,
      "defense": 10,
      "damageMin": 10,
      "damageMax": 14,
      "hp": 150,
      "speed": 0,
      "initiative": 4,
      "shots": 999,
      "growth": 0,
      "traits": ["shooter"],
      "description": "Kriegsmaschine: beschlagnahmt jede Runde den stärksten Feind. Skill Kriegsmaschinen I."
    },
    {
      "id": "war_tent",
      "name": "Erste-Hilfe-Zelt",
      "factionId": "war",
      "tier": 0,
      "attack": 0,
      "defense": 5,
      "damageMin": 0,
      "damageMax": 0,
      "hp": 100,
      "speed": 0,
      "initiative": 4,
      "growth": 0,
      "traits": [],
      "description": "Kriegsmaschine: verbindet jede Runde den verwundetesten eigenen Stapel. Skill Kriegsmaschinen II."
    },
    {
      "id": "war_catapult",
      "name": "Katapult",
      "factionId": "war",
      "tier": 0,
      "attack": 12,
      "defense": 5,
      "damageMin": 20,
      "damageMax": 30,
      "hp": 120,
      "speed": 0,
      "initiative": 4,
      "shots": 999,
      "growth": 0,
      "traits": ["shooter"],
      "description": "Kriegsmaschine: schleudert Felsen, zerschmettert Belagerungsmauern. Skill Kriegsmaschinen III."
    },
    {
      "id": "war_ammo",
      "name": "Munitionswagen",
      "factionId": "war",
      "tier": 0,
      "attack": 0,
      "defense": 5,
      "damageMin": 0,
      "damageMax": 0,
      "hp": 100,
      "speed": 0,
      "initiative": 4,
      "growth": 0,
      "traits": [],
      "description": "Kriegsmaschine: füllt die Schussvorräte erschöpfter Schützen auf. Skill Kriegsmaschinen III."
    }
  ],
  "heroClasses": [
    {
      "id": "sun_knight",
      "name": "Ritter",
      "factionId": "sonnenbund",
      "statWeights": {
        "ATTACK": 3,
        "DEFENSE": 3,
        "POWER": 1,
        "KNOWLEDGE": 1
      },
      "skillPool": [
        "logistics",
        "offense",
        "defense_art",
        "leadership",
        "estates",
        "luck",
        "war_machines"
      ]
    },
    {
      "id": "sun_cleric",
      "name": "Klerikerin",
      "factionId": "sonnenbund",
      "statWeights": {
        "ATTACK": 1,
        "DEFENSE": 1,
        "POWER": 3,
        "KNOWLEDGE": 3
      },
      "skillPool": [
        "wisdom",
        "learning",
        "leadership",
        "estates",
        "defense_art",
        "luck"
      ]
    },
    {
      "id": "ash_warlord",
      "name": "Kriegsfürst",
      "factionId": "aschenpakt",
      "statWeights": {
        "ATTACK": 3,
        "DEFENSE": 3,
        "POWER": 1,
        "KNOWLEDGE": 1
      },
      "skillPool": [
        "offense",
        "logistics",
        "leadership",
        "defense_art",
        "estates",
        "luck",
        "war_machines"
      ]
    },
    {
      "id": "ash_warlock",
      "name": "Hexenlord",
      "factionId": "aschenpakt",
      "statWeights": {
        "ATTACK": 1,
        "DEFENSE": 1,
        "POWER": 3,
        "KNOWLEDGE": 3
      },
      "skillPool": [
        "wisdom",
        "learning",
        "offense",
        "estates",
        "luck",
        "defense_art"
      ]
    }
  ],
  "heroes": [
    {
      "id": "alaric_dawnblade",
      "name": "Alaric Morgenklinge",
      "title": "Schild der Lichtwacht",
      "classId": "sun_knight",
      "factionId": "sonnenbund",
      "attack": 3,
      "defense": 2,
      "power": 1,
      "knowledge": 1,
      "startArmy": [
        {
          "creatureId": "sun_militia",
          "count": 20
        },
        {
          "creatureId": "sun_archer",
          "count": 8
        }
      ],
      "startSkills": [
        "offense"
      ],
      "startSpells": [],
      "biography": "Alaric verlor drei Brüder im Splitterfall. Seitdem schläft er in Rüstung und nennt sein Schwert 'Rechnung'. Er glaubt, die Sonne selbst warte auf ihn.",
      "portraitSeed": 11
    },
    {
      "id": "seraphina_lightveil",
      "name": "Seraphina Lichtschleier",
      "title": "Stimme der Kathedrale",
      "classId": "sun_cleric",
      "factionId": "sonnenbund",
      "attack": 1,
      "defense": 1,
      "power": 3,
      "knowledge": 2,
      "startArmy": [
        {
          "creatureId": "sun_militia",
          "count": 14
        },
        {
          "creatureId": "sun_archer",
          "count": 10
        }
      ],
      "startSkills": [
        "wisdom"
      ],
      "startSpells": [
        "heal",
        "ice_shield",
        "mass_haste"
      ],
      "biography": "Seraphina hört das Erste Licht singen. Sie heilt, was heilbar ist, und verdammt den Rest mit perfekter Höflichkeit.",
      "portraitSeed": 23
    },
    {
      "id": "malgar_souldrinker",
      "name": "Malgar Seelenzehrer",
      "title": "Herold des Risses",
      "classId": "ash_warlord",
      "factionId": "aschenpakt",
      "attack": 3,
      "defense": 2,
      "power": 1,
      "knowledge": 1,
      "startArmy": [
        {
          "creatureId": "ash_imp",
          "count": 25
        },
        {
          "creatureId": "ash_sulfurblade",
          "count": 6
        }
      ],
      "startSkills": [
        "offense"
      ],
      "startSpells": [],
      "biography": "Malgar verkaufte seinen Namen für eine Armee. Wer ihn fragt, wer er war, wird Teil der Antwort.",
      "portraitSeed": 41
    },
    {
      "id": "lilith_emberveil",
      "name": "Lilith Glutschleier",
      "title": "Flüsterin am Riss",
      "classId": "ash_warlock",
      "factionId": "aschenpakt",
      "attack": 1,
      "defense": 1,
      "power": 3,
      "knowledge": 2,
      "startArmy": [
        {
          "creatureId": "ash_imp",
          "count": 18
        },
        {
          "creatureId": "ash_sulfurblade",
          "count": 8
        }
      ],
      "startSkills": [
        "wisdom"
      ],
      "startSpells": [
        "fireball",
        "mass_slow"
      ],
      "biography": "Lilith war Bibliothekarin, bevor der Riss ihre Bibliothek fraß. Jetzt zitiert sie aus Asche. Exakt. Gnadenlos.",
      "portraitSeed": 59
    }
  ],
  "skills": [
    {
      "id": "logistics",
      "name": "Logistik",
      "maxLevel": 3,
      "effectsPerLevel": {
        "MOVEMENT": 75
      },
      "description": "+75 Bewegungspunkte pro Stufe."
    },
    {
      "id": "estates",
      "name": "Vermögen",
      "maxLevel": 3,
      "effectsPerLevel": {
        "GOLD_DAY": 350
      },
      "description": "+350 Gold pro Tag und Stufe."
    },
    {
      "id": "offense",
      "name": "Angriffskunst",
      "maxLevel": 3,
      "effectsPerLevel": {
        "CREATURE_DMG_PCT": 10
      },
      "description": "+10% Kreatur-Schaden pro Stufe."
    },
    {
      "id": "defense_art",
      "name": "Verteidigungskunst",
      "maxLevel": 3,
      "effectsPerLevel": {
        "DMG_REDUCE_PCT": 8
      },
      "description": "-8% erlittener Schaden pro Stufe."
    },
    {
      "id": "wisdom",
      "name": "Weisheit",
      "maxLevel": 3,
      "effectsPerLevel": {
        "POWER": 1
      },
      "description": "+1 Zauberkraft pro Stufe."
    },
    {
      "id": "learning",
      "name": "Gelehrsamkeit",
      "maxLevel": 3,
      "effectsPerLevel": {
        "KNOWLEDGE": 1
      },
      "description": "+1 Wissen pro Stufe."
    },
    {
      "id": "leadership",
      "name": "Führung",
      "maxLevel": 3,
      "effectsPerLevel": {
        "MORALE": 1
      },
      "description": "+1 Moral pro Stufe."
    },
    {
      "id": "luck",
      "name": "Glück",
      "maxLevel": 3,
      "effectsPerLevel": {
        "LUCK": 1
      },
      "description": "+1 Glück pro Stufe."
    },
    {
      "id": "war_machines",
      "name": "Kriegsmaschinen",
      "maxLevel": 3,
      "effectsPerLevel": {
        "WARMACHINE": 1
      },
      "description": "Stufe I: Balliste, II: +Erste-Hilfe-Zelt, III: +Katapult & Munitionswagen – automatisch im Kampf im Einsatz."
    }
  ],
  "spells": [
    {
      "id": "fireball",
      "name": "Feuerball",
      "school": "Feuer",
      "level": 1,
      "manaCost": 12,
      "effect": "DAMAGE",
      "value": 30,
      "perPower": 14,
      "target": "ENEMY",
      "aoe": true,
      "description": "Flächenschaden (AoE): 30 + 14×ZK Schaden auf ALLE feindlichen Stapel."
    },
    {
      "id": "mass_slow",
      "name": "Massen-Trägheit",
      "school": "Erde",
      "level": 2,
      "manaCost": 10,
      "effect": "DEBUFF",
      "value": -4,
      "statCode": "INI",
      "duration": 2,
      "target": "ENEMY",
      "mass": true,
      "description": "Massenzauber: -4 Initiative für alle feindlichen Stapel, 2 Runden."
    },
    {
      "id": "mass_haste",
      "name": "Massen-Eile",
      "school": "Luft",
      "level": 2,
      "manaCost": 10,
      "effect": "BUFF",
      "value": 4,
      "statCode": "INI",
      "duration": 2,
      "target": "ALLY",
      "mass": true,
      "description": "Massenzauber: +4 Initiative für alle eigenen Stapel, 2 Runden."
    },
    {
      "id": "ice_shield",
      "name": "Eispanzer",
      "school": "Wasser",
      "level": 1,
      "manaCost": 5,
      "effect": "BUFF",
      "value": 3,
      "statCode": "DEF",
      "duration": 3,
      "target": "ALLY",
      "description": "+3 Verteidigung für 3 Runden."
    },
    {
      "id": "lightning",
      "name": "Blitzschlag",
      "school": "Luft",
      "level": 2,
      "manaCost": 10,
      "effect": "DAMAGE",
      "value": 60,
      "perPower": 20,
      "target": "ENEMY",
      "description": "60 + 20×ZK Schaden."
    },
    {
      "id": "blessing",
      "name": "Segen",
      "school": "Licht",
      "level": 1,
      "manaCost": 5,
      "effect": "BUFF",
      "value": 3,
      "statCode": "ATK",
      "duration": 3,
      "target": "ALLY",
      "description": "+3 Angriff für 3 Runden."
    },
    {
      "id": "weakness",
      "name": "Schwäche",
      "school": "Schatten",
      "level": 1,
      "manaCost": 4,
      "effect": "DEBUFF",
      "value": -2,
      "statCode": "ATK",
      "duration": 2,
      "target": "ENEMY",
      "description": "-2 Angriff für 2 Runden."
    },
    {
      "id": "slow",
      "name": "Verlangsamen",
      "school": "Erde",
      "level": 1,
      "manaCost": 5,
      "effect": "DEBUFF",
      "value": -3,
      "statCode": "INI",
      "duration": 3,
      "target": "ENEMY",
      "description": "-3 Initiative für 3 Runden."
    },
    {
      "id": "heal",
      "name": "Heilung",
      "school": "Licht",
      "level": 1,
      "manaCost": 6,
      "effect": "HEAL",
      "value": 40,
      "perPower": 10,
      "target": "ALLY",
      "description": "Heilt 40 + 10×ZK Treffer."
    },
    {
      "id": "arcane_surge",
      "name": "Arkaner Schub",
      "school": "Licht",
      "level": 2,
      "manaCost": 8,
      "effect": "BUFF",
      "value": 3,
      "statCode": "INI",
      "duration": 2,
      "target": "ALLY",
      "description": "+3 Initiative für 2 Runden."
    }
  ],
  "artifacts": [
    {
      "id": "a_sword_of_dawn",
      "name": "Morgenklinge",
      "slot": "WEAPON",
      "rarity": "MEDIUM",
      "effects": {
        "ATTACK": 2
      },
      "description": "Schwert, das bei Sonnenaufgang summt."
    },
    {
      "id": "a_shield_of_order",
      "name": "Schild der Ordnung",
      "slot": "ARMOR",
      "rarity": "MEDIUM",
      "effects": {
        "DEFENSE": 2
      },
      "description": "Turmschild eines gefallenen Hochmeisters."
    },
    {
      "id": "a_helm_of_light",
      "name": "Lichthelm",
      "slot": "HEAD",
      "rarity": "MINOR",
      "effects": {
        "KNOWLEDGE": 1
      },
      "description": "Stahlhelm mit gebötem Visier."
    },
    {
      "id": "a_boots_of_haste",
      "name": "Stiefel des Tempos",
      "slot": "BOOTS",
      "rarity": "MINOR",
      "effects": {
        "MOVEMENT": 150
      },
      "description": "Solen, die den Weg finden."
    },
    {
      "id": "a_ring_of_minds",
      "name": "Ring der Sinne",
      "slot": "RING",
      "rarity": "MEDIUM",
      "effects": {
        "POWER": 2
      },
      "description": "Achat, der Gedanken schärft."
    },
    {
      "id": "a_cloak_of_embers",
      "name": "Glutmantel",
      "slot": "MISC",
      "rarity": "MINOR",
      "effects": {
        "CREATURE_DMG_PCT": 5
      },
      "description": "Fasert sich nie, glimmt immer."
    },
    {
      "id": "a_amulet_of_stone",
      "name": "Steinamulett",
      "slot": "NECK",
      "rarity": "MINOR",
      "effects": {
        "DEFENSE": 1
      },
      "description": "Runenstein am Lederriss."
    },
    {
      "id": "a_gauntlets_of_war",
      "name": "Kriegshandschuhe",
      "slot": "WEAPON",
      "rarity": "MAJOR",
      "effects": {
        "ATTACK": 3,
        "MORALE": 1
      },
      "description": "Fausthandschuhe, in denen Schlachten nachklingen."
    },
    {
      "id": "a_orb_of_aether",
      "name": "Ätherorbe",
      "slot": "MISC",
      "rarity": "MAJOR",
      "effects": {
        "POWER": 3
      },
      "description": "Glaskugel mit gefangenem Splitterfall."
    },
    {
      "id": "a_crown_of_domination",
      "name": "Krone der Herrschaft",
      "slot": "HEAD",
      "rarity": "RELIC",
      "effects": {
        "ATTACK": 3,
        "DEFENSE": 3,
        "POWER": 2,
        "KNOWLEDGE": 2
      },
      "description": "Diadem der ersten Könige Eldorias."
    }
  ],
  "artifactSets": [
    {
      "id": "set_light",
      "name": "Orden des Lichts",
      "pieces": [
        "a_sword_of_dawn",
        "a_shield_of_order",
        "a_helm_of_light"
      ],
      "bonuses": {
        "2": {
          "MORALE": 1
        },
        "3": {
          "ATTACK": 2,
          "MORALE": 1
        }
      }
    },
    {
      "id": "set_ash",
      "name": "Pakt der Glut",
      "pieces": [
        "a_cloak_of_embers",
        "a_orb_of_aether",
        "a_gauntlets_of_war"
      ],
      "bonuses": {
        "2": {
          "LUCK": 1
        },
        "3": {
          "CREATURE_DMG_PCT": 10
        }
      }
    }
  ],
  "buildings": [
    {
      "id": "sun_up1",
      "name": "Kaserne",
      "factionId": "sonnenbund",
      "cost": {
        "GOLD": 800,
        "WOOD": 5
      },
      "requires": [
        "sun_dw1"
      ],
      "effects": {
        "upgrade": 1
      },
      "creatureId": "sun_legionnaire",
      "description": "Modernisiert Milizsoldaten zu Legionären."
    },
    {
      "id": "sun_up2",
      "name": "Meisterwerkstatt",
      "factionId": "sonnenbund",
      "cost": {
        "GOLD": 1600,
        "WOOD": 8,
        "ORE": 5
      },
      "requires": [
        "sun_dw2"
      ],
      "effects": {
        "upgrade": 1
      },
      "creatureId": "sun_marksman",
      "description": "Modernisiert Bogenschützen zu Meisterschützen."
    },
    {
      "id": "sun_up3",
      "name": "Königliche Voliere",
      "factionId": "sonnenbund",
      "cost": {
        "GOLD": 2600,
        "CRYSTAL": 5
      },
      "requires": [
        "sun_dw3"
      ],
      "effects": {
        "upgrade": 1
      },
      "creatureId": "sun_royal_griffin",
      "description": "Modernisiert Greifenreiter zu Königsgrifen."
    },
    {
      "id": "ash_up1",
      "name": "Blutgrube",
      "factionId": "aschenpakt",
      "cost": {
        "GOLD": 800,
        "ORE": 5
      },
      "requires": [
        "ash_dw1"
      ],
      "effects": {
        "upgrade": 1
      },
      "creatureId": "ash_familiar",
      "description": "Modernisiert Teufelsbrut zu Vertrauten."
    },
    {
      "id": "ash_up2",
      "name": "Klingenschmiede",
      "factionId": "aschenpakt",
      "cost": {
        "GOLD": 1600,
        "ORE": 8
      },
      "requires": [
        "ash_dw2"
      ],
      "effects": {
        "upgrade": 1
      },
      "creatureId": "ash_blade_master",
      "description": "Modernisiert Schwefelklingen zu Klingenmeistern."
    },
    {
      "id": "ash_up3",
      "name": "Dreifacher Zwinger",
      "factionId": "aschenpakt",
      "cost": {
        "GOLD": 2600,
        "GEMS": 5
      },
      "requires": [
        "ash_dw3"
      ],
      "effects": {
        "upgrade": 1
      },
      "creatureId": "ash_cerberus",
      "description": "Modernisiert Höllenhunde zu Zerberussen."
    },
    {
      "id": "gen_market",
      "name": "Marktplatz",
      "factionId": null,
      "cost": {
        "GOLD": 500,
        "WOOD": 5
      },
      "requires": [],
      "effects": {
        "income_gold": 500
      },
      "description": "+500 Gold pro Tag."
    },
    {
      "id": "gen_tavern",
      "name": "Taverne",
      "factionId": null,
      "cost": {
        "GOLD": 800,
        "WOOD": 5,
        "ORE": 5
      },
      "requires": [],
      "effects": {
        "hero_limit": 2
      },
      "description": "+2 Heldenplätze."
    },
    {
      "id": "gen_mage_guild",
      "name": "Magiergilde",
      "factionId": null,
      "cost": {
        "GOLD": 1200,
        "WOOD": 5,
        "ORE": 5,
        "CRYSTAL": 2
      },
      "requires": [],
      "effects": {
        "spells": 1
      },
      "description": "Stufe-1-Zauber für Helden in der Stadt."
    },
    {
      "id": "gen_mage_guild_2",
      "name": "Magiergilde II",
      "factionId": null,
      "cost": {
        "GOLD": 2500,
        "ORE": 10,
        "CRYSTAL": 4
      },
      "requires": [
        "gen_mage_guild"
      ],
      "effects": {
        "spells": 2
      },
      "description": "Lehrt auch Stufe-2-Zauber."
    },
    {
      "id": "gen_mage_guild_3",
      "name": "Magiergilde III",
      "factionId": null,
      "cost": {
        "GOLD": 5000,
        "CRYSTAL": 8,
        "GEMS": 4
      },
      "requires": [
        "gen_mage_guild_2"
      ],
      "effects": {
        "spells": 3
      },
      "description": "Lehrt auch Stufe-3-Zauber."
    },
    {
      "id": "gen_mage_guild_4",
      "name": "Magiergilde IV",
      "factionId": null,
      "cost": {
        "GOLD": 9000,
        "CRYSTAL": 15,
        "GEMS": 10,
        "AETHER": 5
      },
      "requires": [
        "gen_mage_guild_3"
      ],
      "effects": {
        "spells": 4
      },
      "description": "Lehrt auch Stufe-4-Zauber."
    },
    {
      "id": "gen_fort",
      "name": "Festung",
      "factionId": null,
      "cost": {
        "GOLD": 1500,
        "WOOD": 5,
        "ORE": 10
      },
      "requires": [],
      "effects": {
        "fort_def": 4,
        "growth_pct": 20
      },
      "description": "+4 Stadtverteidigung, +20% Wachstum."
    },
    {
      "id": "sun_core",
      "name": "Zitadelle des Lichts",
      "factionId": "sonnenbund",
      "cost": {
        "GOLD": 1000
      },
      "requires": [],
      "effects": {
        "income_gold": 300
      },
      "description": "Herz der Lichtwacht. +300 Gold pro Tag."
    },
    {
      "id": "sun_dw1",
      "name": "Wachturm",
      "factionId": "sonnenbund",
      "cost": {
        "GOLD": 400,
        "WOOD": 5
      },
      "requires": [],
      "effects": {},
      "creatureId": "sun_militia",
      "description": "Rekrutiert Milizsoldaten."
    },
    {
      "id": "sun_dw2",
      "name": "Schießstand",
      "factionId": "sonnenbund",
      "cost": {
        "GOLD": 900,
        "WOOD": 8
      },
      "requires": [
        "sun_dw1"
      ],
      "effects": {},
      "creatureId": "sun_archer",
      "description": "Rekrutiert Bogenschützen."
    },
    {
      "id": "sun_dw3",
      "name": "Greifenhorst",
      "factionId": "sonnenbund",
      "cost": {
        "GOLD": 1800,
        "WOOD": 10,
        "CRYSTAL": 4
      },
      "requires": [
        "sun_dw2"
      ],
      "effects": {},
      "creatureId": "sun_griffin_rider",
      "description": "Rekrutiert Greifenreiter."
    },
    {
      "id": "sun_dw4",
      "name": "Palast der Paladine",
      "factionId": "sonnenbund",
      "cost": {
        "GOLD": 3800,
        "ORE": 12,
        "CRYSTAL": 8
      },
      "requires": [
        "sun_dw3"
      ],
      "effects": {},
      "creatureId": "sun_paladin",
      "description": "Rekrutiert Paladine."
    },
    {
      "id": "sun_dw5",
      "name": "Himmelsportal",
      "factionId": "sonnenbund",
      "cost": {
        "GOLD": 8000,
        "CRYSTAL": 20,
        "GEMS": 10
      },
      "requires": [
        "sun_dw4",
        "gen_fort"
      ],
      "effects": {},
      "creatureId": "sun_archangel",
      "description": "Rekrutiert Erzengel."
    },
    {
      "id": "ash_core",
      "name": "Pfuhlherz",
      "factionId": "aschenpakt",
      "cost": {
        "GOLD": 1000
      },
      "requires": [],
      "effects": {
        "income_gold": 300
      },
      "description": "Herz der Glutfeste. +300 Gold pro Tag."
    },
    {
      "id": "ash_dw1",
      "name": "Brutgrube",
      "factionId": "aschenpakt",
      "cost": {
        "GOLD": 350,
        "WOOD": 3
      },
      "requires": [],
      "effects": {},
      "creatureId": "ash_imp",
      "description": "Rekrutiert Teufelsbrut."
    },
    {
      "id": "ash_dw2",
      "name": "Schmiede der Qual",
      "factionId": "aschenpakt",
      "cost": {
        "GOLD": 850,
        "ORE": 8
      },
      "requires": [
        "ash_dw1"
      ],
      "effects": {},
      "creatureId": "ash_sulfurblade",
      "description": "Rekrutiert Schwefelklingen."
    },
    {
      "id": "ash_dw3",
      "name": "Zwinger",
      "factionId": "aschenpakt",
      "cost": {
        "GOLD": 1750,
        "ORE": 10,
        "GEMS": 4
      },
      "requires": [
        "ash_dw2"
      ],
      "effects": {},
      "creatureId": "ash_hound",
      "description": "Rekrutiert Höllenhunde."
    },
    {
      "id": "ash_dw4",
      "name": "Seelentempel",
      "factionId": "aschenpakt",
      "cost": {
        "GOLD": 3700,
        "GEMS": 12,
        "ORE": 8
      },
      "requires": [
        "ash_dw3"
      ],
      "effects": {},
      "creatureId": "ash_succubus",
      "description": "Rekrutiert Sukkuben."
    },
    {
      "id": "ash_dw5",
      "name": "Riss zum Abgrund",
      "factionId": "aschenpakt",
      "cost": {
        "GOLD": 8000,
        "GEMS": 20,
        "AETHER": 5
      },
      "requires": [
        "ash_dw4",
        "gen_fort"
      ],
      "effects": {},
      "creatureId": "ash_pitlord",
      "description": "Rekrutiert Grubenfürsten."
    }
  ],
  "terrains": [
    {
      "id": "grass",
      "name": "Grasland",
      "costMult": 1,
      "passable": true
    },
    {
      "id": "sand",
      "name": "Sand",
      "costMult": 1.5,
      "passable": true
    },
    {
      "id": "forest",
      "name": "Wald",
      "costMult": 2,
      "passable": true
    },
    {
      "id": "hills",
      "name": "Hügel",
      "costMult": 2,
      "passable": true
    },
    {
      "id": "mountain",
      "name": "Gebirge",
      "costMult": 1,
      "passable": false
    },
    {
      "id": "water",
      "name": "Wasser",
      "costMult": 1,
      "passable": false
    },
    {
      "id": "swamp",
      "name": "Sumpf",
      "costMult": 2.5,
      "passable": true
    },
    {
      "id": "snow",
      "name": "Schnee",
      "costMult": 2.5,
      "passable": true
    }
  ],
  "scenarios": [
    {
      "id": "first_sparks",
      "name": "Erste Funken",
      "description": "Lichtwacht gegen Glutfeste: Wer die Minen der Vorlande hält, hält die Woche.",
      "mapW": 28,
      "mapH": 20,
      "seed": 0,
      "players": [
        {
          "color": "BLUE",
          "name": "Spieler",
          "factionId": "sonnenbund",
          "isHuman": true,
          "heroDefId": "alaric_dawnblade",
          "townName": "Lichtwacht",
          "startResources": {
            "GOLD": 5000,
            "WOOD": 20,
            "ORE": 20
          }
        },
        {
          "color": "RED",
          "name": "Glutlegion",
          "factionId": "aschenpakt",
          "isHuman": false,
          "heroDefId": "malgar_souldrinker",
          "townName": "Glutfeste",
          "startResources": {
            "GOLD": 5000,
            "WOOD": 20,
            "ORE": 20
          }
        }
      ],
      "proc": {
        "goldMines": 2,
        "sawmills": 2,
        "orePits": 2,
        "crystalMines": 1,
        "gemMines": 1,
        "aetherMines": 1,
        "piles": 8,
        "chests": 5,
        "artifacts": 3,
        "guards": 9,
        "guardPowerBase": 120,
        "guardPowerScale": 90
      },
      "dayLimit": null
    },
    {
      "id": "ashen_march",
      "name": "Aschenmarsch",
      "description": "Drei Banner im Sturm: Du, die Glutlegion und der Verratene Orden. Nur einer hält die Vorlande.",
      "mapW": 35,
      "mapH": 25,
      "seed": 0,
      "players": [
        {
          "color": "BLUE",
          "name": "Spieler",
          "factionId": "sonnenbund",
          "isHuman": true,
          "heroDefId": "seraphina_lightveil",
          "townName": "Lichtwacht",
          "startResources": {
            "GOLD": 6000,
            "WOOD": 25,
            "ORE": 25,
            "CRYSTAL": 2
          }
        },
        {
          "color": "RED",
          "name": "Glutlegion",
          "factionId": "aschenpakt",
          "isHuman": false,
          "heroDefId": "malgar_souldrinker",
          "townName": "Glutfeste",
          "startResources": {
            "GOLD": 6000,
            "WOOD": 25,
            "ORE": 25,
            "CRYSTAL": 2
          }
        },
        {
          "color": "GREEN",
          "name": "Verräter-Orden",
          "factionId": "sonnenbund",
          "isHuman": false,
          "heroDefId": "alaric_dawnblade",
          "townName": "Sankt Wacht",
          "startResources": {
            "GOLD": 6000,
            "WOOD": 25,
            "ORE": 25,
            "CRYSTAL": 2
          }
        }
      ],
      "proc": {
        "goldMines": 3,
        "sawmills": 3,
        "orePits": 3,
        "crystalMines": 2,
        "gemMines": 2,
        "aetherMines": 2,
        "piles": 12,
        "chests": 8,
        "artifacts": 5,
        "guards": 14,
        "guardPowerBase": 160,
        "guardPowerScale": 110
      },
      "dayLimit": null
    },
    {
      "id": "throne_duel",
      "name": "Thronduell (Hotseat)",
      "description": "Zwei Spieler, ein Gerät: Reicht das Gerät herum und entscheidet, wer Eldorias Vorlande regiert.",
      "mapW": 21,
      "mapH": 15,
      "seed": 0,
      "players": [
        {
          "color": "BLUE",
          "name": "Spieler 1",
          "factionId": "sonnenbund",
          "isHuman": true,
          "heroDefId": "alaric_dawnblade",
          "townName": "Lichtwacht",
          "startResources": {
            "GOLD": 5000,
            "WOOD": 20,
            "ORE": 20
          }
        },
        {
          "color": "RED",
          "name": "Spieler 2",
          "factionId": "aschenpakt",
          "isHuman": true,
          "heroDefId": "malgar_souldrinker",
          "townName": "Glutfeste",
          "startResources": {
            "GOLD": 5000,
            "WOOD": 20,
            "ORE": 20
          }
        }
      ],
      "proc": {
        "goldMines": 2,
        "sawmills": 2,
        "orePits": 2,
        "crystalMines": 1,
        "gemMines": 1,
        "aetherMines": 1,
        "piles": 8,
        "chests": 6,
        "artifacts": 4,
        "guards": 10,
        "guardPowerBase": 130,
        "guardPowerScale": 95
      },
      "dayLimit": null
    }
  ],
  "campaigns": [],
  "texts": {
    "week_of_growth": "Die Brüterien wimmeln: Wochenzuwachs in allen Behausungen!",
    "lore_eldenfall": "Vor 300 Jahren zersprang der Himmel Eldorias. Was fiel, waren Splitter – und was aus den Splittern kroch, regiert heute.",
    "town_captured": "Eine Stadt hat den Herrscher gewechselt!",
    "hero_falls": "Ein Held ist gefallen."
  }
}""".trimIndent()
