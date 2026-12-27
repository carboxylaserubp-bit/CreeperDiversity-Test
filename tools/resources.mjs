import {readFileSync, mkdirSync, writeFileSync} from "node:fs";
import {dirname, join} from "node:path";
import assert from "node:assert/strict";
import {egg} from "./eggs.mjs";

const root = process.argv[2] || "build/resources";
const rocks = {
  stone: "石头", granite: "花岗岩", andesite: "安山岩", diorite: "闪长岩",
  sandstone: "砂岩", red_sandstone: "红砂岩", calcite: "方解石", deepslate: "深板岩",
  tuff: "凝灰岩", dripstone_block: "滴水石块", grass_block: "草方块",
  oak_log: "橡木原木",
  spruce_log: "云杉原木",
  birch_log: "白桦原木",
  jungle_log: "丛林原木",
  acacia_log: "金合欢原木",
  dark_oak_log: "深色橡木原木",
  mangrove_log: "红树原木",
  cherry_log: "樱花原木",
  pale_oak_log: "苍白橡木原木",
  poplar_log: "杨木原木"
};
const ns = "creeperdiversity";
const output = (path, obj) => {
  const file = join(root, path + ".json");
  mkdirSync(dirname(file), {recursive: true});
  writeFileSync(file, JSON.stringify(obj, null, 2) + "\n");
};
const asset = (name, obj) => output("assets/" + ns + "/" + name, obj);
const face = readFileSync("src/main/java/dev/creeperdiversity/client/Face.java", "utf8");
const lights = face.match(/LIGHT = \{([\d, ]+)\}/)[1].split(",").map(Number);
const tints = lights.map(n => ({type: "minecraft:constant", value: 0xff000000 | n * 0x010101}));
const pattern = [...face.matchAll(/"([.0-9]{8})"/g)].map(match => match[1]);
assert.equal(pattern.length, 8);
const mask = [];
for (const [row, pixels] of pattern.entries()) {
  for (const run of pixels.matchAll(/(\d)\1*/g)) {
    const x = 16 - 2 * run.index;
    const y = 16 - 2 * row;
    const tintindex = Number(run[1]);
    assert(tintindex < tints.length);
    mask.push({
      from: [x - run[0].length * 2, y - 2, -0.025], to: [x, y, 0],
      faces: {north: {texture: "#side", cullface: "north", tintindex}}
    });
  }
}
const names = {zh_cn: {}, en_us: {}};
names.zh_cn["itemGroup.creeperdiversity.variants"] = "苦力怕变种";
names.en_us["itemGroup.creeperdiversity.variants"] = "Creeper Diversity";
const values = [], logs = [];
const sides = ["north","east","south","west"];
const faces = Object.fromEntries([...sides,"up","down"].map(face =>
  [face, {texture: "#" + face, cullface: face}]));
asset("models/block/mimic", {
  parent: "minecraft:block/block",
  textures: {particle: "#side",
    ...Object.fromEntries(sides.map(face => [face, "#side"]))},
  elements: [{from: [0,0,0], to: [16,16,16], faces}, ...mask]
});
for (const [rock, zh] of Object.entries(rocks)) {
  const id = rock + "_creeper";
  const model = ns + ":block/" + id;
  const side = "minecraft:block/" + rock;
  const sand = rock.endsWith("sandstone");
  const up = sand || rock === "deepslate" ? side + "_top" : side;
  const down = sand ? side + "_bottom" : up;
  const grass = rock === "grass_block";
  const log = rock.endsWith("_log");
  if (log) {
    logs.push(ns + ":" + id);
    const end = side + "_top";
    asset("models/block/" + id, {parent: ns + ":block/mimic", textures: {side, up: end, down: end}});
    // Model-local X runs across the face, Z runs into it. Rotate the bark UVs too.
    for (const axis of ["x", "z"]) {
      const ends = axis === "x" ? ["east", "west"] : ["north", "south"];
      const bark = Object.fromEntries(Object.keys(faces).map(name => [name, {
        cullface: name, texture: ends.includes(name) ? "#end" : "#side",
        rotation: ends.includes(name) || (axis === "z" && ["up","down"].includes(name)) ? 0 : 90
      }]));
      const overlay = mask.map(m => ({...m, faces: {north: {...m.faces.north,
        texture: axis === "x" ? "#side" : "#end", rotation: axis === "x" ? 90 : 0}}}));
      asset("models/block/" + id + "_" + axis, {
        parent: "minecraft:block/block", textures: {particle: side, side, end},
        elements: [{from: [0,0,0], to: [16,16,16], faces: bark}, ...overlay]
      });
    }
    const variants = {};
    for (const [i, face] of sides.entries()) for (const axis of ["x","y","z"]) {
      const local = i % 2 ? ({x:"z", y:"y", z:"x"})[axis] : axis;
      variants["axis=" + axis + ",facing=" + face] = {model: model + (local === "y" ? "" : "_" + local), y:i*90};
    }
    asset("blockstates/" + id, {variants});
  } else if (grass) {
    const overlay = Object.fromEntries(sides.map(face =>
      [face, {texture: "#overlay", cullface: face, tintindex: tints.length}]));
    asset("models/block/" + id, {
      parent: "minecraft:block/block",
      textures: {particle: "minecraft:block/dirt", down: "minecraft:block/dirt",
        up: side + "_top", side: side + "_side", overlay: side + "_side_overlay",
        ...Object.fromEntries(sides.map(face => [face, side + "_side"]))},
      elements: [
        {from: [0,0,0], to: [16,16,16], faces: {...faces, up: {...faces.up, tintindex: tints.length}}},
        {from: [0,0,0], to: [16,16,16], faces: overlay}, ...mask
      ]
    });
    asset("models/block/" + id + "_snow", {
      parent: ns + ":block/mimic",
      textures: {side: side + "_snow", up: side + "_top", down: "minecraft:block/dirt"}
    });
    const variants = {};
    for (const [i, face] of sides.entries()) for (const snowy of [false, true]) {
      variants["facing=" + face + ",snowy=" + snowy] = {model: model + (snowy ? "_snow" : ""), y:i*90};
    }
    asset("blockstates/" + id, {variants});
  } else asset("models/block/" + id, {parent: ns + ":block/mimic", textures: {side, up, down}});
  if (!log && !grass) asset("blockstates/" + id, {variants: Object.fromEntries(sides.map((face, index) =>
    ["facing=" + face, {model, y: index * 90}]))});
  asset("items/" + id, {model: {type: "minecraft:model", model, tints: grass ? [...tints, {type: "minecraft:grass", temperature: .5, downfall: 1}] : tints}});
  const key = "block." + ns + "." + id;
  names.zh_cn[key] = zh + "苦力怕方块";
  names.en_us[key] = rock.replaceAll("_", " ").replace(/\b\w/g, c => c.toUpperCase()) + " Creeper Block";
  const eggId = id + "_spawn_egg";
  const eggKey = "item." + ns + "." + eggId;
  names.zh_cn[eggKey] = zh + "苦力怕刷怪蛋";
  names.en_us[eggKey] = names.en_us[key].replace(/ Block$/, " Spawn Egg");
  const icon = ns + ":item/" + eggId;
  asset("items/" + eggId, {model: {type: "minecraft:model", model: icon}});
  asset("models/item/" + eggId, {parent: "minecraft:item/generated", textures: {layer0: icon}});
  const png = join(root, "assets", ns, "textures/item", eggId + ".png");
  mkdirSync(dirname(png), {recursive: true});
  writeFileSync(png, egg(rock));
  if (!grass && !log) values.push(ns + ":" + id);
}
for (const [lang, entries] of Object.entries(names)) asset("lang/" + lang, entries);
output("data/minecraft/tags/block/mineable/pickaxe", {replace: false, values});
for (const tag of ["mineable/shovel", "supports_vegetation"]) {
  output("data/minecraft/tags/block/" + tag, {replace: false, values: [ns + ":grass_block_creeper"]});
}
for (const tag of ["mineable/axe", "prevents_nearby_leaf_decay", "blocks_motion_no_leaves"]) {
  output("data/minecraft/tags/block/" + tag, {replace: false,
    values: tag === "blocks_motion_no_leaves" ? [...logs, ns + ":grass_block_creeper"] : logs});
}
