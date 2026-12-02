# Changelog

## 0.0.3

Curios is now a required dependency.

### Heart Orb and Heart spells
- **Heart Orb** (Curios `orb` slot): bind it to your colony's Heart by sneak-using it on the Heart (owner and officers only). Hold
  **H** to charge a beam from the colony's source, **Y** to detonate, **O** to cancel. Each tier costs more source and hits harder.
  Charged source is refunded on death, logout, dimension change, taking the orb off or server stop. The orb's heart glows in your
  kingdom's color.
- **Heart Beam** form glyph: a beam that damages creatures, breaks blocks and resolves the rest of the spell on each hit. It spares
  friends and your own colony. Works with AOE, Extend Time, Amplify, Pierce and Sensitive (Sensitive breaks no blocks).
- **Heart Sword** form glyph: a huge sword in your kingdom's color that sweeps 180 degrees in front of you, cutting blocks and
  knocking creatures back.
- **Heart Rain** form glyph: a casting circle high above you rains spell projectiles over its area.
- **Heart Charge** augment: hold to charge any Heart form from your worn orb, release to fire. Charging slows you.
- Rune circle in your kingdom's color while charging (uses Ars Zero's circle when installed).
- Original sounds that grow louder with each tier, never deafening.

### Kingdom Style
- New **Style** tab on the Source Sanctum: owners and officers pick the spell style (Ars's spellbook style page) for the whole
  kingdom, covering battlemage attacks and heals, the colony's magelights and sconces, and the Heart spells. With Ars Zero installed
  they can also pick the casting circle. Players' own spellbook spells keep their own style.

### Source
- **Workers' tithe:** workers feed the Heart a little source as they do their jobs (crafting, building, harvesting, deliveries,
  kills and more). The source arcs into the sky as a glowing mote in your kingdom's color and lands in the Heart. Rates are set per
  statistic in the `[work_tithe]` config.
- **Kingdom Source Jar:** a source jar bound to your colony's Heart. It shows the Heart's source and fills from or drains into it,
  wherever it stands and in any dimension. Bind it by sneak-using the item on the Heart. Crafted at the Enchanting Apparatus.

### Fixes
- Magelights in the colony can be recolored again. Lights that had lost their dye color are taken back on the next sweep.
- A Mage Tower's battlemages no longer have their gear requests completed by another mage's delivery.
- Battlemages no longer target colony members.
- Two colonies with the same id in different dimensions no longer share crafting queues.
- New colonies clear leftover data from an earlier colony with the same id.
- Citizen status icons now show properly.
