// Offline retrieval diagnostic. No ASR, model, or application state required.
import { readFileSync } from "node:fs";

const load = name => JSON.parse(readFileSync(
  new URL("../app/src/main/assets/data/" + name + ".json", import.meta.url), "utf8"
));
const overlay = load("pokemon_champions_overlay");
const legal = new Set(overlay.entries.filter(e => e.legalInCurrentReg).map(e => e.pokemonId));
const species = load("pokemon_base").pokemon.filter(p => !legal.size || legal.has(p.id));
// Mirrors MoveData.isDamageCalculable in MasterModels.kt for the bundled data.
const excluded = new Set([
  "counter", "mirror_coat", "metal_burst", "comeuppance", "fissure", "horn_drill",
  "guillotine", "sheer_cold", "super_fang", "ruination", "endeavor", "final_gambit", "beat_up"
]);
const moves = load("moves").moves.filter(m =>
  m.category !== "STATUS" && m.specialRule !== "HP_HALVING" && !excluded.has(m.id)
);
const normalize = text => text.normalize("NFKC").toLowerCase()
  .replace(/[ァ-ヶ]/g, c => String.fromCharCode(c.charCodeAt(0) - 96)).replace(/\s/g, "");

function distance(a, b) {
  const row = Array.from({ length: b.length + 1 }, (_, i) => i);
  for (const c of a) {
    let diagonal = row[0]++;
    for (let j = 1; j <= b.length; j++) {
      const above = row[j];
      row[j] = Math.min(diagonal + Number(c !== b[j - 1]), row[j - 1] + 1, above + 1);
      diagonal = above;
    }
  }
  return row[b.length];
}

// Aliases are labels for evaluation only. Each form counts as a separate candidate.
const aliases = Object.entries(load("voice-aliases"));
function report(label, data) {
  const index = data.map(x => ({
    name: x.nameJa,
    keys: [...new Set([x.nameJa, x.nameEn, ...x.searchKeys].map(normalize))]
      .filter(k => k.length >= 2 && !/^[a-z]{1,2}$/.test(k))
  }));
  const rows = [];
  for (const [alias, expected] of aliases) {
    const target = index.find(x => x.name === expected);
    if (!target) continue;
    const query = normalize(alias);
    const scores = index.map(x => Math.min(...x.keys.map(k => distance(query, k))));
    const score = scores[index.indexOf(target)];
    // Count the last position of the tied group, independent of master file ordering.
    const rank = scores.filter(s => s <= score).length;
    const best = Math.min(...scores);
    rows.push({ alias, expected, rank, exact: target.keys.includes(query),
      first: index.filter((_, i) => scores[i] === best).map(x => x.name) });
  }
  for (const [subset, cases] of [["all", rows], ["non-exact", rows.filter(r => !r.exact)]]) {
    console.log(label, data.length, subset, "n", cases.length,
      ...[1, 5, 10, 20].map(k => "top" + k + "=" + cases.filter(r => r.rank <= k).length));
  }
  if (process.argv.includes("--details")) {
    for (const row of rows) console.log(JSON.stringify(row));
  }
}

console.log("Regulation", overlay.regulationId);
report("species", species);
report("moves", moves);
