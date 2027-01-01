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
  poplar_log: "杨木原木",
  oak_leaves: "橡树叶",
  spruce_leaves: "云杉树叶",
  birch_leaves: "白桦树叶",
  jungle_leaves: "丛林树叶",
  acacia_leaves: "金合欢树叶",
  dark_oak_leaves: "深色橡树叶",
  mangrove_leaves: "红树叶",
  cherry_leaves: "樱花树叶",
  pale_oak_leaves: "苍白橡树叶",
  red_poplar_leaves: "红色杨树叶",
  orange_poplar_leaves: "橙色杨树叶",
  yellow_poplar_leaves: "黄色杨树叶",
  azalea_leaves: "杜鹃树叶",
  packed_ice: "浮冰",
  air: "空气",
  cactus: "仙人掌",
  obsidian: "黑曜石",
  crying_obsidian: "哭泣的黑曜石",
  flowering_azalea_leaves: "盛开的杜鹃树叶"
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
function mineralTints(name) {
  const rgb = face.split(name + " = {")[1].split("}")[0].split(",").map(Number);
  assert.equal(rgb.length, tints.length);
  assert(rgb.every(Number.isInteger));
  return rgb.map(value => ({type: "minecraft:constant", value: 0xff000000 | value}));
}
const minerals = new Map([["obsidian", mineralTints("OBSIDIAN")], ["crying_obsidian", mineralTints("CRYING")]]);
const pattern = [...face.matchAll(/"([.0-9]{8})"/g)].map(match => match[1]);
assert.equal(pattern.length, 8);
const airMax = Number(face.match(/AIR_MAX_TONE = (\d+)/)[1]);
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
const iceSubtitle = "subtitles.creeperdiversity.ice_fuse";
names.zh_cn[iceSubtitle] = "浮冰苦力怕引信点燃";
names.en_us[iceSubtitle] = "Packed Ice Creeper primes";
asset("sounds", Object.fromEntries(Array.from({length:5}, (_, i) =>
  ["entity.packed_ice_creeper.prime_" + i, {subtitle:iceSubtitle, sounds:[ns + ":ice_" + i]}])));
const values = [], logs = [], leaves = [];
const leafColors = {spruce_leaves: 0x619961, birch_leaves: 0x80a755, mangrove_leaves: 0x92bf49,
  oak_leaves: 0x48b518, acacia_leaves: 0x48b518, jungle_leaves: 0x48b518, dark_oak_leaves: 0x48b518};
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
  const leaf = rock.endsWith("_leaves");
  if (rock === "air") {
    // A single, two-sided plane: no supporting cube, no cull face.
    const pixels = mask.filter(m => m.faces.north.tintindex <= airMax).map(({from, to}) => {
      const mark = {texture:"#ink", tintindex:0};
      return {from:[4 + from[0]/2, 2 + from[1]/2, 8], to:[4 + to[0]/2, 2 + to[1]/2, 8],
        faces:{north:mark, south:mark}};
    });
    assert.equal(pixels.reduce((n, p) => n + p.to[0] - p.from[0], 0), 20);
    asset("models/block/" + id, {parent:"minecraft:block/block",
      textures:{particle:"minecraft:block/gray_concrete", ink:"minecraft:block/gray_concrete"},
      elements:pixels});
  } else if (rock === "cactus") {
    // Match the inset sides while keeping the full top and bottom textures.
    const skin = side + "_side";
    const panel = (from, to, directions) => ({from, to, faces: Object.fromEntries(
      directions.map(d => [d, {texture:"#side", uv:[0,0,16,16]}]))});
    const ink = mask.map(m => ({...m, from:[m.from[0],m.from[1],.975], to:[m.to[0],m.to[1],1]}));
    asset("models/block/" + id, {parent:"minecraft:block/block",
      textures:{particle:skin, side:skin, up:side+"_top", down:side+"_bottom"},
      elements:[{from:[0,0,0],to:[16,16,16],faces:{up:faces.up,down:faces.down}},
        panel([0,0,1],[16,16,15],["north","south"]), panel([1,0,0],[15,16,16],["west","east"]), ...ink]});
  } else if (leaf) {
    leaves.push(ns + ":" + id);
    const canopy = Object.fromEntries(Object.entries(faces).map(([name, face]) =>
      [name, {...face, texture: "#side", tintindex: tints.length}]));
    const underside = mask.map(({from, to, faces}) => ({
      from: [from[0], -.025, 16 - to[1]], to: [to[0], 0, 16 - from[1]],
      faces: {down: {texture: "#mark", cullface: "down", tintindex: faces.north.tintindex}}
    }));
    asset("models/block/" + id, {
      parent: "minecraft:block/block", textures: {particle: side, side, mark: "minecraft:block/gray_concrete"},
      elements: [{from: [0,0,0], to: [16,16,16], faces: canopy}, ...underside]
    });
    // Show the mark on the inventory-facing side so it cannot be mistaken for ordinary foliage.
    const iconMask = mask.map(m => ({...m, faces:{north:{...m.faces.north, texture:"#mark"}}}));
    asset("models/item/" + id, {
      parent: "minecraft:block/block", textures: {particle: side, side, mark: "minecraft:block/gray_concrete"},
      elements: [{from: [0,0,0], to: [16,16,16], faces: canopy}, ...iconMask]
    });
    asset("blockstates/" + id, {variants: {"": {model}}});
  } else if (log) {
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
  } else if (minerals.has(rock)) {
    // A neutral texture keeps the six shades visible against very dark material.
    const ink = mask.map(m => ({...m, faces:{north:{...m.faces.north, texture:"#ink"}}}));
    asset("models/block/" + id, {parent: ns + ":block/mimic",
      textures: {side, up, down, ink:"minecraft:block/snow"},
      elements: [{from:[0,0,0], to:[16,16,16], faces}, ...ink]});
  } else asset("models/block/" + id, {parent: ns + ":block/mimic", textures: {side, up, down}});
  if (!log && !grass && !leaf) asset("blockstates/" + id, {variants: Object.fromEntries(sides.map((face, index) =>
    ["facing=" + face, {model, y: index * 90}]))});
  asset("items/" + id, {model: {type: "minecraft:model", model: leaf ? ns + ":item/" + id : model, tints: rock === "air" ? [{type:"minecraft:constant",value:-16777216}] : leaf ? [...tints, {type:"minecraft:constant",value:0xff000000 | (leafColors[rock] ?? 0xffffff)}] : grass ? [...tints, {type: "minecraft:grass", temperature: .5, downfall: 1}] : minerals.get(rock) ?? tints}});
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
  if (rock !== "air" && rock !== "cactus" && !grass && !log && !leaf) values.push(ns + ":" + id);
}
for (const [lang, entries] of Object.entries(names)) asset("lang/" + lang, entries);
output("data/minecraft/tags/block/support_override_cactus_flower", {replace:false, values:[ns + ":cactus_creeper"]});
output("data/minecraft/tags/block/mineable/pickaxe", {replace: false, values});
for (const tag of ["needs_diamond_tool", "dragon_immune"]) {
  output("data/minecraft/tags/block/" + tag, {replace: false,
    values: [ns + ":obsidian_creeper", ns + ":crying_obsidian_creeper"]});
}
for (const tag of ["mineable/shovel", "supports_vegetation"]) {
  output("data/minecraft/tags/block/" + tag, {replace: false, values: [ns + ":grass_block_creeper"]});
}
for (const tag of ["mineable/axe", "prevents_nearby_leaf_decay"]) {
  output("data/minecraft/tags/block/" + tag, {replace: false, values: logs});
}
// 26.3 reads heightmaps (rain, snow) and suffocation from this tag. Leaves join through
// minecraft:leaves, and the air face must stay passable.
output("data/minecraft/tags/block/blocks_motion_no_leaves", {replace: false,
  values: [...values, ...logs, ns + ":grass_block_creeper", ns + ":cactus_creeper"]});
assert.equal(leaves.length, 14);
for (const tag of ["leaves", "mineable/hoe"]) {
  output("data/minecraft/tags/block/" + tag, {replace: false, values: leaves});
}
