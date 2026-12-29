import {crc32, deflateSync} from "node:zlib";
import assert from "node:assert/strict";

// Original 16px icons. The same silhouette and shadow direction hold the set
// together. Speckles and strata vary with the material.
const colors = {
  stone:           [0x89898b, 0x68696c, 0xb1b1b3],
  granite:         [0xad7461, 0x744e47, 0xd9a58a],
  andesite:        [0x909596, 0x54585c, 0xc4c7c6],
  diorite:         [0xc6c5c2, 0x727174, 0xf5f3ed],
  sandstone:       [0xe6d299, 0xc5a967, 0xfff1bf],
  red_sandstone:   [0xc76c28, 0x93401c, 0xe89946],
  calcite:         [0xe1deda, 0xaca5ac, 0xfffcf8],
  deepslate:       [0x575560, 0x36343e, 0x82818a],
  tuff:            [0x767e70, 0x4c544e, 0xa1a191],
  dripstone_block: [0x956c56, 0x634838, 0xbb9376],
  grass_block:     [0x906845, 0x65452e, 0xc89868],
  oak_log: [0x866338, 0x513e27, 0xb49b65],
  spruce_log: [0x523a22, 0x302310, 0x836645],
  birch_log: [0xd6d5cc, 0x4a453e, 0xf5f3e9],
  jungle_log: [0x695330, 0x40391c, 0x97844b],
  acacia_log: [0x676257, 0x493e37, 0xc56d43],
  dark_oak_log: [0x42301d, 0x241a10, 0x735133],
  mangrove_log: [0x5c4939, 0x352727, 0xa7413a],
  cherry_log: [0x432735, 0x25151f, 0xf19eb7],
  pale_oak_log: [0x645856, 0x363235, 0xd5d6c7],
  poplar_log: [0x928476, 0x574639, 0xeaa439],
  oak_leaves: [0x598c35, 0x305727, 0x91bd54],
  spruce_leaves: [0x426c57, 0x223b39, 0x719a7d],
  birch_leaves: [0x88a854, 0x496b30, 0xb0cf7e],
  jungle_leaves: [0x4f972b, 0x28551b, 0xa1ce35],
  acacia_leaves: [0xa89b43, 0x665d2a, 0xcdc36b],
  dark_oak_leaves: [0x316533, 0x153c19, 0x668e3c],
  mangrove_leaves: [0x75933b, 0x40541f, 0xb1c458],
  cherry_leaves: [0xe6a4bf, 0xc4648c, 0xffe1ea],
  pale_oak_leaves: [0xa8aaa0, 0x63695c, 0xd3d5cd],
  red_poplar_leaves: [0xb33427, 0x742519, 0xe3603f],
  orange_poplar_leaves: [0xe27827, 0x9e4315, 0xfbae44],
  yellow_poplar_leaves: [0xdebd32, 0xa1771a, 0xfce665],
  azalea_leaves: [0x5e882c, 0x375018, 0x97b945],
  air: [0xc4eafa, 0x202936, 0xfaffff],
  flowering_azalea_leaves: [0x638339, 0x3c531f, 0xe992ed],
  packed_ice: [0x94b6ef, 0x527cc8, 0xe9faff],
  obsidian: [0x42365f, 0x221d38, 0x776599],
  crying_obsidian: [0x642ca1, 0x2b194c, 0xd385ff],
  cactus: [0x539531, 0x285021, 0x99c861]
};
const rows = [
  "................",
  "......oooo......",
  ".....ohhmho.....",
  "....ohmhmmso....",
  "...ohhhmhmwso...",
  "...ohmmmmmwso...",
  "..ohmDDmmKDmso..",
  "..ohmDKwmDDwso..",
  "..omhmmDKmmwso..",
  "..ohwmDKKKmwso..",
  "..ommmKKKDwwso..",
  "...owmDmwKwso...",
  "...oswmwmwsso...",
  "....oossssoo....",
  "......oooo......",
  "................"
];

function uint(n) {
  const b = Buffer.alloc(4);
  b.writeUInt32BE(n);
  return b;
}

function chunk(type, data) {
  const block = Buffer.concat([Buffer.from(type), data]);
  return Buffer.concat([uint(data.length), block, uint(crc32(block))]);
}

export function egg(rock) {
  const palette = colors[rock];
  const salt = Object.keys(colors).indexOf(rock);
  const light = {o: .29, h: 1.26, m: 1, w: .83, s: .62, D: .26, K: .08};
  const scan = Buffer.alloc(16 * 65);
  for (let y = 0; y < 16; y++) {
    assert.equal(rows[y].length, 16);
    for (let x = 0; x < 16; x++) {
      const pixel = rows[y][x];
      if (pixel === ".") continue;
      const grain = ((x * 17 + y * 11 + x * y * 7 + salt * 13) % 23);
      const stripe = rock.endsWith("sandstone") && (y === 5 || y === 12);
      const fleck = "hmws".includes(pixel) ? (stripe || grain < 6 ? 1 : grain > 16 ? 2 : 0) : 0;
      const shell = rock === "grass_block" && (y < 5 || (y === 5 && grain < 10))
        ? [0x79a847, 0x507736, 0xa0cb65] : palette;
      const offset = y * 65 + 1 + x * 4;
      if (rock === "air" && (pixel === "D" || pixel === "K")) {
        scan[offset + 3] = 255;
        continue;
      }
      for (let k = 0; k < 3; k++) {
        const c = (shell[fleck] >>> (16 - k * 8)) & 255;
        const shine = pixel === "h" && x + y < 10 ? 32 : 0;
        scan[offset + k] = Math.min(255, Math.round(c * light[pixel] + shine));
      }
      scan[offset + 3] = 255;
    }
  }
  const header = Buffer.concat([uint(16), uint(16), Buffer.from([8, 6, 0, 0, 0])]);
  return Buffer.concat([Buffer.from("89504e470d0a1a0a", "hex"), chunk("IHDR", header),
    chunk("IDAT", deflateSync(scan)), chunk("IEND", Buffer.alloc(0))]);
}
