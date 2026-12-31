// S6 3D 장면. design-draft/app/scene3d.js에서 가져와, 크기를 간섭 확인 API의 dimensions로 잡는다.
// 좌표(mm): x = 보드 쪽 +, 옆 유리 쪽 -. y = 위. z = 앞 +, 뒤 -.
// 모양은 대표 모델이고 치수만 제품 값이다. 판정은 하지 않고, 걸린 mm는 API의 issues를 그대로 쓴다.
import * as THREE from 'three'
import { OrbitControls } from 'three/addons/controls/OrbitControls.js'
import { RoomEnvironment } from 'three/addons/environments/RoomEnvironment.js'
import { RoundedBoxGeometry } from 'three/addons/geometries/RoundedBoxGeometry.js'
import { MeshoptDecoder } from 'three/addons/libs/meshopt_decoder.module.js'
import { GLTFLoader } from 'three/addons/loaders/GLTFLoader.js'
import { CSS2DObject, CSS2DRenderer } from 'three/addons/renderers/CSS2DRenderer.js'
import { mergeGeometries } from 'three/addons/utils/BufferGeometryUtils.js'
import boardUrl from './models/cc_board.glb?url'
import boardCoveredUrl from './models/cc_board_covered.glb?url'
import caseUrl from './models/cc_case.glb?url'
import caseDualUrl from './models/cc_case_dual.glb?url'
import gpu3Url from './models/cc_gpu3.glb?url'
import gpuAeroUrl from './models/cc_gpu_aero.glb?url'
import gpuEagleUrl from './models/cc_gpu_eagle.glb?url'
import gpuGamingUrl from './models/cc_gpu_gaming.glb?url'
import cpuUrl from './models/cpu.glb?url'
import psuUrl from './models/psu.glb?url'
import { createEffects } from './sceneEffects.js'

const V = (x = 0, y = 0, z = 0) => new THREE.Vector3(x, y, z)

// API가 치수를 모르면(null) 그림을 그리는 데만 쓰는 크기. 판정에는 쓰지 않는다
const DEFAULTS = {
  CASE: { shape: 'TOWER', heightMm: 450, gpuMaxMm: 360, coolerMaxMm: 165 },
  GPU: { lengthMm: 280, thickMm: 50, heightMm: 130 },
  COOLER: { type: 'AIR', widthMm: 125, depthMm: 92, heightMm: 155, radFans: 2 },
  RAM: { sticks: 2, heightMm: 32 },
  PSU: { lengthMm: 150 },
  BOARD: { formFactor: 'ATX', ramSlots: 4 },
}
// 세로 × 앞뒤 (mm)
const BOARD_SIZES = { ATX: [305, 244], 'M-ATX': [244, 244], 'M-ITX': [170, 170] }

function withDefaults(dimensions) {
  return Object.fromEntries(
    Object.entries(DEFAULTS).map(([kind, defaults]) => {
      const known = Object.entries(dimensions[kind] ?? {}).filter(([, value]) => value != null)
      return [kind, { ...defaults, ...Object.fromEntries(known) }]
    }),
  )
}

// ---------- 재질 ----------

const PM = (options) => new THREE.MeshPhysicalMaterial(options)
const MATERIALS = {
  dark: PM({ color: 0x1c1f23, metalness: 0.35, roughness: 0.48 }),
  panel: PM({ color: 0x2b2f35, metalness: 0.6, roughness: 0.36, clearcoat: 0.3, clearcoatRoughness: 0.4 }),
  fan: PM({ color: 0x15171a, roughness: 0.55 }),
  metal: PM({ color: 0xc8ccd1, metalness: 1, roughness: 0.26 }),
  fin: PM({ color: 0xb4bac1, metalness: 1, roughness: 0.34 }),
  pcb: PM({ color: 0x16191c, roughness: 0.62 }),
  accent: PM({ color: 0xffffff, emissive: 0xe4eeff, emissiveIntensity: 1.1, roughness: 0.4 }),
  glass: PM({ color: 0x39424a, roughness: 0.05, transparent: true, opacity: 0.1, depthWrite: false, envMapIntensity: 2, side: THREE.DoubleSide }),
  tube: PM({ color: 0x17191c, roughness: 0.7 }),
  nickel: PM({ color: 0xd9d8d4, metalness: 1, roughness: 0.18 }),
  body: PM({ color: 0x1e2125, metalness: 0.5, roughness: 0.42 }),
  blade: PM({ color: 0x1a1c20, roughness: 0.38, side: THREE.DoubleSide }),
  glow: PM({ color: 0xf4f8ff, emissive: 0xdce8ff, emissiveIntensity: 0.9, roughness: 0.3 }),
  gold: PM({ color: 0xd3ad5c, metalness: 1, roughness: 0.3 }),
}

// 두 칸 케이스 모델의 재질. 이름은 모델에 적힌 것과 같다
const CASE_MATERIALS = {
  panel: PM({ color: 0x24272c, metalness: 0.4, roughness: 0.5 }),
  steel: PM({ color: 0x30343a, metalness: 0.35, roughness: 0.6, side: THREE.DoubleSide }),
  rubber: PM({ color: 0x17191c, roughness: 0.8 }),
  metal: MATERIALS.metal,
  glow: MATERIALS.glow,
  glass: MATERIALS.glass,
  glass_side: MATERIALS.glass,
}

const WHITE_MATERIALS = {
  panel: PM({ color: 0xc9cdd2, metalness: 0.05, roughness: 0.5 }),
  steel: PM({ color: 0xb4b9bf, metalness: 0.05, roughness: 0.6, side: THREE.DoubleSide }),
}
// 기본 탑 모델은 재질 이름 대신 부위 이름으로 칠한다
const WHITE_PARTS = { front: 'panel', case: 'panel', top: 'steel', inside: 'steel', back: 'steel' }

const WHITE_COOLER = new Map(
  ['fan', 'body', 'panel', 'blade', 'tube', 'fin'].map((name) => [
    MATERIALS[name],
    PM({ color: name === 'blade' ? 0xdfe3e7 : 0xc9cdd2, metalness: 0.05, roughness: 0.5, side: MATERIALS[name].side }),
  ]),
)

// 어두운 회색만 밝게 바꾼다. 금색 단자처럼 색이 있는 곳과 밝은 곳은 그대로 둔다
function lighten(data) {
  for (let i = 0; i < data.length; i += 4) {
    const high = Math.max(data[i], data[i + 1], data[i + 2])
    const low = Math.min(data[i], data[i + 1], data[i + 2])
    if (high > 150 || high - low > 40) continue
    const light = 206 - high * 0.6
    data[i] = light - 4
    data[i + 1] = light
    data[i + 2] = light + 5
  }
}

const whitened = new Map()

// 그래픽카드 모델은 여러 색이 그림 한 장에 모여 있어서 재질이 아니라 그림을 바꾼다
function whiten(material) {
  if (!whitened.has(material) && !material.map?.image) {
    const white = material.clone()
    const pixel = [white.color.getHex() >> 16, (white.color.getHex() >> 8) & 255, white.color.getHex() & 255, 255]
    lighten(pixel)
    white.color.setRGB(pixel[0] / 255, pixel[1] / 255, pixel[2] / 255, THREE.SRGBColorSpace)
    whitened.set(material, white)
  }
  if (!whitened.has(material)) {
    const { image } = material.map
    const canvas = Object.assign(document.createElement('canvas'), { width: image.width, height: image.height })
    const context = canvas.getContext('2d')
    context.drawImage(image, 0, 0)
    const pixels = context.getImageData(0, 0, image.width, image.height)
    lighten(pixels.data)
    context.putImageData(pixels, 0, 0)
    const white = material.clone()
    white.map = material.map.clone()
    white.map.source = new THREE.Source(canvas)
    white.map.needsUpdate = true
    white.metalnessMap = null
    white.metalness = 0.1
    white.roughness = 0.5
    whitened.set(material, white)
  }
  return whitened.get(material)
}

// ---------- 모델 불러오기 ----------

const URLS = { case: caseUrl, caseDual: caseDualUrl, board: boardUrl, boardCovered: boardCoveredUrl, gpu3: gpu3Url, gpuAero: gpuAeroUrl, gpuEagle: gpuEagleUrl, gpuGaming: gpuGamingUrl, psu: psuUrl, cpu: cpuUrl }
const loading = {}

function eachMesh(root, visit) {
  root.traverse((object) => object.isMesh && visit(object))
}

// 모델마다 손보는 것. 실제 제품 로고와 글자는 모델 파일에서 미리 지웠다
const PREPARE = {
  case: (mesh) => {
    if (/glass/i.test(mesh.name)) mesh.userData.isGlass = true
    else if (mesh.material.color.getHex() === 0) {
      // 원본은 새까만 색이라 회색 단계를 준다
      mesh.material = mesh.material.clone()
      mesh.material.color.set(/fan/.test(mesh.name) ? 0x1c1f22 : /inside/.test(mesh.name) ? 0x353a40 : 0x1f2226)
      mesh.material.metalness = 0.25
      mesh.material.roughness = 0.6
    }
  },
  caseDual: (mesh) => {
    const name = mesh.material.name.replace(/\.\d+$/, '')
    if (name === 'glass_side') mesh.userData.isGlass = true
    mesh.material = CASE_MATERIALS[name] ?? MATERIALS.panel
    if (name.startsWith('glass')) mesh.castShadow = false
  },
  // 용량을 줄이려고 법선 없이 저장한 모델이다. 그늘 계산에 필요해서 여기서 면마다 만든다
  boardCovered: (mesh) => {
    mesh.geometry = mesh.geometry.toNonIndexed()
    mesh.geometry.computeVertexNormals()
  },
  psu: useOwnMaterial,
  cpu: useOwnMaterial,
}

function useOwnMaterial(mesh) {
  mesh.material = MATERIALS[mesh.material.name.replace(/\.\d+$/, '')] ?? mesh.material
}

async function loadModel(name) {
  const { scene } = await new GLTFLoader().setMeshoptDecoder(MeshoptDecoder).loadAsync(URLS[name])
  eachMesh(scene, (mesh) => {
    mesh.castShadow = mesh.receiveShadow = true
    PREPARE[name]?.(mesh)
  })
  return scene
}

// 케이스, 보드, 그래픽카드 모델은 고른 모양 하나씩만 받는다
async function loadModels(...chosen) {
  const names = [...chosen, 'psu', 'cpu']
  const models = await Promise.all(
    names.map((name) => {
      loading[name] ??= loadModel(name).catch((error) => {
        delete loading[name] // 다음에 열 때 다시 불러온다
        throw error
      })
      return loading[name]
    }),
  )
  return Object.fromEntries(names.map((name, index) => [name, models[index]]))
}

// ---------- 직접 만드는 부품: 쿨러, 수랭, 램 ----------
// 바깥(옆 유리) 방향이 -x이고, 원점은 보드에 닿는 면의 가운데다

function mesh(geometry, material, position, parent) {
  const made = new THREE.Mesh(geometry, material)
  made.position.set(...position)
  made.castShadow = made.receiveShadow = true
  parent.add(made)
  return made
}

function box(width, height, depth, radius = 0) {
  if (radius === 0) return new THREE.BoxGeometry(width, height, depth)
  return new RoundedBoxGeometry(width, height, depth, 3, Math.min(radius, width / 2 - 0.05, height / 2 - 0.05, depth / 2 - 0.05))
}

function cylinder(radius, length, axis) {
  const geometry = new THREE.CylinderGeometry(radius, radius, length, 40)
  return axis === 'x' ? geometry.rotateZ(Math.PI / 2) : geometry.rotateX(Math.PI / 2)
}

function tube(points, radius, material, parent) {
  const curve = new THREE.CatmullRomCurve3(points, false, 'catmullrom', 0.25)
  return mesh(new THREE.TubeGeometry(curve, 64, radius, 14, false), material, [0, 0, 0], parent)
}

// 얇은 방열핀을 한 축으로 촘촘히 놓는다
function stack(geometry, material, count, step, axis, start, parent) {
  const fins = new THREE.InstancedMesh(geometry, material, count)
  const matrix = new THREE.Matrix4()
  for (let i = 0; i < count; i++) {
    const at = start.clone()
    at[axis] += i * step
    fins.setMatrixAt(i, matrix.makeTranslation(at.x, at.y, at.z))
  }
  fins.castShadow = fins.receiveShadow = true
  parent.add(fins)
}

// XY 평면에 놓인 팬. 날개는 전원을 켤 때 돌린다
function fan(size, thick) {
  const group = new THREE.Group()
  const half = size / 2
  const outer = half - 2.5
  const inner = size * 0.17
  const shape = new THREE.Shape()
  shape.moveTo(-half, -half).lineTo(half, -half).lineTo(half, half).lineTo(-half, half).lineTo(-half, -half)
  shape.holes.push(new THREE.Path().absarc(0, 0, outer, 0, Math.PI * 2, true))
  mesh(new THREE.ExtrudeGeometry(shape, { depth: thick, bevelEnabled: false, curveSegments: 48 }), MATERIALS.fan, [0, 0, -thick / 2], group)

  const blades = Array.from({ length: 9 }, (_, i) => {
    const angle = (i / 9) * Math.PI * 2
    const at = (radius, turn) => [radius * Math.cos(angle + turn), radius * Math.sin(angle + turn)]
    const middle = (inner + outer) / 2
    const blade = new THREE.Shape()
    blade.moveTo(...at(inner, -0.16))
    blade.quadraticCurveTo(...at(middle, -0.02), ...at(outer - 1.5, 0.12))
    blade.quadraticCurveTo(...at(outer - 0.5, 0.36), ...at(outer - 1.5, 0.58))
    blade.quadraticCurveTo(...at(middle, 0.42), ...at(inner, 0.26))
    const geometry = new THREE.ExtrudeGeometry(blade, { depth: 1.1, bevelEnabled: false, curveSegments: 12 })
    return geometry.applyMatrix4(new THREE.Matrix4().makeRotationAxis(V(...at(1, 0.2)), 0.5))
  })
  const rotor = mesh(mergeGeometries(blades), MATERIALS.blade, [0, 0, 0], group)
  rotor.userData.spins = true
  mesh(cylinder(inner, thick * 0.62, 'z'), MATERIALS.fan, [0, 0, 0], group)
  mesh(cylinder(inner * 0.72, 1, 'z'), MATERIALS.metal, [0, 0, thick * 0.31 + 0.3], group)
  return group
}

// 듀얼타워는 같은 방열판과 팬을 앞뒤로 두 번 놓는다
function airCooler({ widthMm, depthMm, heightMm, shape }) {
  const group = new THREE.Group()
  const count = shape === 'DUAL' ? 2 : 1
  const depth = depthMm / count
  for (let i = 0; i < count; i++) {
    const center = depthMm / 2 - depth * (i + 0.5)
    const tower = finTower(widthMm, depth, heightMm, center)
    tower.position.z = center
    group.add(tower)
  }
  mesh(box(8, 42, 42, 1.5), MATERIALS.nickel, [-4, 0, 0], group)
  mesh(box(5, 78, 14, 1.5), MATERIALS.body, [-10, 0, 0], group)
  return group
}

// center는 쿨러 가운데에서 이 방열판까지의 거리. 파이프를 가운데 받침으로 모을 때 쓴다
function finTower(width, depth, height, center) {
  const group = new THREE.Group()
  const fanThick = Math.min(25, depth / 2)
  const finDepth = depth - fanThick - 2
  const finZ = -depth / 2 + finDepth / 2
  const top = -(height - 5)
  const bottom = -Math.max(Math.min(30, height / 2), height - 128)
  stack(box(0.45, width, finDepth), MATERIALS.fin, Math.floor((bottom - top) / 2.3), 2.3, 'x', V(top, 0, finZ), group)
  mesh(box(3, width - 6, finDepth - 4, 1.2), MATERIALS.panel, [top - 1.5, 0, finZ], group)
  for (const [i, z] of [-12, 0, 12].entries()) {
    const y = width * 0.2 + i * width * 0.08
    const pipe = finZ + z
    tube(
      [V(top - 5, -y, pipe), V(bottom, -y, pipe), V(-16, -y * 0.8, pipe), V(-6, -y * 0.35, z * 0.4 - center), V(-6, y * 0.35, z * 0.4 - center), V(-16, y * 0.8, pipe), V(bottom, y, pipe), V(top - 5, y, pipe)],
      3,
      MATERIALS.nickel,
      group,
    )
  }
  const size = Math.min(120, height - 10)
  const front = fan(size, fanThick)
  front.position.set(top + size / 2, 0, depth / 2 - fanThick / 2)
  group.add(front)
  return group
}

function pump() {
  const group = new THREE.Group()
  const height = 50
  mesh(box(6, 78, 78, 8), MATERIALS.body, [-3, 0, 0], group)
  mesh(cylinder(33, height - 10, 'x'), MATERIALS.body, [-height / 2, 0, 0], group)
  mesh(new THREE.TorusGeometry(31.5, 1.1, 10, 80).rotateY(Math.PI / 2), MATERIALS.glow, [-(height - 4), 0, 0], group)
  return group
}

// 윗면에 눕혀 단다 (01 5-1 v2.31). 앞뒤(z)로 길고 팬은 아래쪽
function radiator(length) {
  const group = new THREE.Group()
  const count = Math.round(length / 120)
  stack(box(0.35, 25, length - 30), MATERIALS.body, 68, 1.6, 'x', V(-54, 0, 0), group)
  for (const side of [-1, 1]) {
    mesh(box(4, 27, length - 28, 1), MATERIALS.body, [side * 58, 0, 0], group)
    mesh(box(120, 30, 15, 3), MATERIALS.body, [0, 0, side * (length / 2 - 7.5)], group)
  }
  for (let i = 0; i < count; i++) {
    const cooling = fan(116, 25)
    cooling.rotation.x = Math.PI / 2
    cooling.position.set(0, -26, (i - (count - 1) / 2) * 120)
    group.add(cooling)
  }
  return group
}

const RAM_LIGHTS = Array.from({ length: 12 }, (_, i) => {
  const color = new THREE.Color().setHSL(i / 13, 0.75, 0.6)
  return PM({ color, emissive: color, emissiveIntensity: 0.8, roughness: 0.4 })
})

function ramStick({ heightMm: height, shape, color }) {
  const group = new THREE.Group()
  mesh(box(height - 2, 133, 1.2), MATERIALS.pcb, [-(height - 2) / 2, 0, 0], group)
  mesh(box(4, 120, 1.3), MATERIALS.gold, [-1, 0, 0], group)
  if (shape === 'BARE') {
    for (const side of [-1, 1])
      for (let i = 0; i < 8; i++) mesh(box(11, 10, 1, 0.2), MATERIALS.fan, [-13, (i < 4 ? -57 : 15) + (i % 4) * 14, side * 1.1], group)
    mesh(box(5, 9, 1, 0.2), MATERIALS.fan, [-13, 0, 1.1], group)
    return group
  }
  const isWhite = color === '화이트'
  const light = shape === 'RGB' ? 9 : 0
  const plate = height - 6 - light
  for (const side of [-1, 1]) {
    mesh(box(plate, 133, 1.6, 0.6), isWhite ? WHITE_COOLER.get(MATERIALS.body) : MATERIALS.body, [-(4 + plate / 2), 0, side * 1.6], group)
    mesh(box(3, 128, 0.6, 0.2), isWhite ? WHITE_COOLER.get(MATERIALS.fan) : MATERIALS.metal, [-(plate + 1), 0, side * 2.5], group)
  }
  if (light) RAM_LIGHTS.forEach((glow, i) => mesh(box(light, 133 / 12, 4.6, 0.3), glow, [-(height - 2 - light / 2), (i - 5.5) * (133 / 12), 0], group))
  return group
}

function ssd() {
  const group = new THREE.Group()
  mesh(box(80, 1, 22, 0.4), MATERIALS.pcb, [0, 0, 0], group)
  mesh(box(58, 1.4, 20, 0.6), MATERIALS.fan, [6, 1.2, 0], group)
  mesh(box(6, 0.8, 19, 0.2), MATERIALS.gold, [-37, 0.2, 0], group)
  return group
}

// ---------- 배치 ----------

// 1x1x1로 만든 모델을 mm로 늘린다. 모델의 +x가 이 장면에서는 -x다
function unit(model, size, center) {
  const part = model.clone()
  part.scale.set(-size[0], size[1], size[2])
  part.position.set(...center)
  return part
}

// 모델의 점 origin을 원점으로 옮기고 축을 돌려 mm로 늘린다
function fit(model, origin, axes, scale) {
  const inner = new THREE.Group()
  inner.add(model.clone())
  inner.matrixAutoUpdate = false
  inner.matrix
    .makeScale(...scale)
    .multiply(new THREE.Matrix4().makeBasis(...axes))
    .multiply(new THREE.Matrix4().makeTranslation(...origin.map((value) => -value)))
  return new THREE.Group().add(inner)
}

// 케이스 모델 안에서 잰 값. rear는 뒤판 안쪽, front는 그래픽카드가 들어가는 끝, tray는 보드 판, glass는 옆 유리 안쪽이다.
// rear에서 front까지가 그래픽카드 최대 길이, CPU 윗면에서 glass까지가 쿨러 최대 높이가 되게 늘린다
const SHAPES = {
  TOWER: { model: 'case', rear: -0.256, front: 0.21, tray: 0.116, glass: -0.135, height: 0.571, boardY: 0.172, boardRoom: 0.375, floor: 0.03, roomFloor: 0.155, top: 0.552 },
  // 두 칸 케이스(넓은 어항형). 파워는 보드 판 뒤쪽 칸(chamber)의 받침(shelf) 위에 세워 넣는다
  DUAL: { model: 'caseDual', rear: -0.222, front: 0.198, tray: 0.049, glass: -0.141, height: 0.477, boardY: 0.066, boardRoom: 0.39, floor: 0.034, roomFloor: 0.034, top: 0.46, chamber: [0.051, 0.138], shelf: 0.194 },
}

// 보드 모델 안에서 잰 자리(mm). 왼쪽 아래 모서리에서 [높이, 앞쪽 거리]다. 램은 첫 칸 자리와 칸 간격이다
const BOARDS = {
  board: { origin: [-2.11, -2.057, 0.098], scale: [94.4, 94.4, 94], socket: [204, 139], slot: 122, ram: [208.5, 192.6, 10.07] },
  boardCovered: { origin: [-0.115, 0, -0.0205], scale: [1000, 1000, 1000], socket: [215, 127.5], slot: 141, ram: [219.5, 181.5, 9] },
}

const boardModelOf = ({ shape, color }) => (shape === 'COVERED' || color === '화이트' ? 'boardCovered' : 'board')

// 덮개 보드의 M-ATX는 큰 보드를 눌러 찌그러뜨리지 않고 아래쪽 61mm를 뺀다. 이름은 모델의 묶음 이름이다
const CUT_MM = 61

function cutBoard(model) {
  const cut = model.clone()
  const part = (name) => cut.getObjectByName(name)
  part('atx').removeFromParent()
  part('bottom').position.y = CUT_MM / 1000
  part('pcb').position.y = CUT_MM / 1000
  part('pcb').scale.y = 0.8
  part('side').position.y = CUT_MM / 1000
  part('side').scale.y = 0.6
  return cut
}

// 덮개 보드 모델은 흰색이다. 블랙이면 재질 색만 바꾼다
const BLACK_BOARD = Object.fromEntries(
  Object.entries({ pcb: 0x14161a, cover: 0x212429, sink: 0x35393f, art: 0x5a5f66, slot: 0x101215, trace: 0x2b2f34 }).map(([name, color]) => [
    name,
    PM({ color, metalness: name === 'sink' ? 0.5 : 0.1, roughness: 0.5, flatShading: true }),
  ]),
)

const shapeOf = (CASE) => SHAPES[CASE.shape] ?? SHAPES.TOWER

function layoutOf({ CASE, BOARD }) {
  const shape = shapeOf(CASE)
  const scale = [(CASE.coolerMaxMm + 20) / (shape.tray - shape.glass), CASE.heightMm / shape.height, CASE.gpuMaxMm / (shape.front - shape.rear)]
  const [boardHeight, boardDepth] = BOARD_SIZES[BOARD.formFactor] ?? BOARD_SIZES.ATX
  // 낮은 케이스에서 보드가 윗면을 뚫고 나오지 않게 한다. 보드 크기 판정(BOARD_SIZE)은 API가 한다
  const boardModel = boardModelOf(BOARD)
  const place = BOARDS[boardModel]
  const room = shape.boardRoom * scale[1]
  // 작은 보드는 큰 보드와 윗변을 맞춘다. 뒷면 단자 구멍이 위쪽에 있다
  const boardY = shape.boardY * scale[1] + Math.min(305, room) - Math.min(boardHeight, room)
  const isCut = boardModel === 'boardCovered' && BOARD.formFactor === 'M-ATX'
  const ky = Math.min(boardHeight, room) / (isCut ? 305 - CUT_MM : 305)
  const kz = boardDepth / 244
  const up = (mm) => boardY + (mm - (isCut ? CUT_MM : 0)) * ky
  const tray = shape.tray * scale[0]
  const rear = shape.rear * scale[2]
  const face = tray - 20
  const glass = shape.glass * scale[0]
  const floor = shape.floor * scale[1]
  return {
    model: shape.model,
    scale,
    ky,
    kz,
    boardModel,
    isCut,
    ram: place.ram.map((mm, index) => (index ? mm * kz : up(mm))),
    tray,
    rear,
    boardY,
    face,
    glass,
    floor,
    psu: psuPlace(shape, scale, floor, (glass + tray) / 2),
    top: shape.top * scale[1],
    // 부품이 들어가는 칸. 탑은 파워 덮개 위부터다
    room: new THREE.Box3(V(glass, shape.roomFloor * scale[1], rear), V(tray, shape.top * scale[1], shape.front * scale[2])),
    socket: V(face, up(place.socket[0]), rear + 3 + place.socket[1] * kz),
    slotY: up(place.slot) + 4,
    gpuX: tray - 14,
  }
}

// 기본 탑의 앞판을 메시나 유리로 바꾼다. 막힌 전면과 모르는 값은 원래 모델 그대로다.
// 숫자는 모델 안에서 잰 자리(m)다
function dressFront(shell, { frontType, color }) {
  if (frontType !== 'MESH' && frontType !== 'GLASS') return
  const found = (name) => shell.children.filter((part) => part.name.startsWith(name))
  const [fans] = found('fan')
  for (const part of found('front')) part.removeFromParent()
  const bar = (size, position, material = CASE_MATERIALS.panel) => mesh(new THREE.BoxGeometry(...size), material, position, shell)
  bar([0.28, 0.014, 0.02], [0, 0.555, 0.254])
  bar([0.28, 0.04, 0.02], [0, 0.035, 0.254])
  for (const side of [-1, 1]) bar([0.05, 0.03, 0.05], [side * 0.112, 0.006, 0.236])
  if (frontType === 'MESH') {
    for (const side of [-1, 1]) bar([0.012, 0.493, 0.02], [side * 0.134, 0.3015, 0.254])
    mesh(new THREE.PlaneGeometry(0.256, 0.493), meshPlate(color === '화이트'), [0, 0.3015, 0.262], shell).castShadow = false
    return
  }
  bar([0.276, 0.493, 0.004], [0, 0.3015, 0.26], MATERIALS.glass).castShadow = false
  // 유리 전면은 바람이 들어올 곳이 없어 팬이 보드 판 앞쪽 옆면에 붙는다. 그래픽카드에 닿지 않게 얇게 그린다
  const side = new THREE.Group()
  const sideFans = cut(fans, ({ y, z }) => z > 0 && y > 0.212)
  sideFans.position.z -= 0.23
  side.add(sideFans)
  side.scale.z = 0.45
  side.rotation.y = -Math.PI / 2
  side.position.set(0.11, 0, 0.158)
  fans.removeFromParent()
  shell.add(side, cut(fans, ({ z }) => z < 0))
}

// 한 덩어리로 된 모델에서 조건에 맞는 면만 남긴다
function cut(part, isKept) {
  part.updateMatrix()
  const { attributes, index } = part.geometry
  const kept = []
  for (let i = 0; i < index.count; i += 3)
    if (isKept(V().fromBufferAttribute(attributes.position, index.getX(i)).applyMatrix4(part.matrix))) kept.push(index.getX(i), index.getX(i + 1), index.getX(i + 2))
  const made = part.clone()
  made.geometry = new THREE.BufferGeometry()
  for (const [name, attribute] of Object.entries(attributes)) made.geometry.setAttribute(name, attribute)
  made.geometry.setIndex(kept)
  return made
}

const plates = {}
function meshPlate(isWhite) {
  if (plates[isWhite]) return plates[isWhite]
  const canvas = document.createElement('canvas')
  canvas.width = canvas.height = 32
  const pen = canvas.getContext('2d')
  pen.fillStyle = '#fff'
  pen.fillRect(0, 0, 32, 32)
  pen.globalCompositeOperation = 'destination-out'
  for (const [x, y] of [[8, 8], [24, 24]]) {
    pen.beginPath()
    pen.arc(x, y, 6.5, 0, Math.PI * 2)
    pen.fill()
  }
  const holes = new THREE.CanvasTexture(canvas)
  holes.wrapS = holes.wrapT = THREE.RepeatWrapping
  holes.repeat.set(32, 62)
  holes.anisotropy = 8
  plates[isWhite] = PM({ color: isWhite ? 0xc9cdd2 : 0x24272c, map: holes, metalness: isWhite ? 0.05 : 0.3, roughness: 0.6, transparent: true, side: THREE.DoubleSide })
  return plates[isWhite]
}

// 파워가 놓이는 자리의 폭과 높이. 좁은 칸에서는 86mm인 쪽을 줄여 그린다. 파워 높이는 판정하지 않는다
function psuPlace({ chamber, shelf }, scale, floor, middle) {
  if (!chamber) {
    const height = Math.min(86, 0.092 * scale[1])
    return { isUpright: false, thick: height, center: [middle + 8, floor + 2 + height / 2] }
  }
  const thick = Math.min(86, (chamber[1] - chamber[0]) * scale[0])
  return { isUpright: true, thick, center: [((chamber[0] + chamber[1]) / 2) * scale[0], shelf * scale[1] + 75] }
}

// 그래픽카드 모델에서 잰 값. origin은 뒤판 쪽 끝, 백플레이트, 보드 쪽 모서리가 만나는 점이고 size는 높이·두께·길이다
const GPUS = {
  gpu3: { origin: [-3.5, 0.479, 1.461], axes: [V(0, 0, 1), V(0, -1, 0), V(1, 0, 0)], size: [2.942, 1.068, 7.29] },
  gpuEagle: { origin: [-0.433, 0.077, 1.272], axes: [V(0, -1, 0), V(-1, 0, 0), V(0, 0, -1)], size: [2.122, 0.784, 4.67] },
  gpuGaming: { origin: [-2.243, 1.282, -0.81], axes: [V(0, 0, 1), V(0, 1, 0), V(-1, 0, 0)], size: [1.635, 0.633, 4.47] },
  gpuAero: { origin: [-6, 2.33, 13.754], axes: [V(-1, 0, 0), V(0, 1, 0), V(0, 0, -1)], size: [10.06, 4.57, 28.265] },
}

// 모양이 적힌 카드는 그 모양으로, 아니면 짧은 카드는 2팬, 긴 흰 카드는 AERO, 나머지는 기본 3팬으로 그린다
function gpuModelOf({ shape, lengthMm, color }) {
  const known = { AERO: 'gpuAero', GAMING: 'gpuGaming' }[shape]
  return known ?? (lengthMm < 270 ? 'gpuEagle' : color === '화이트' ? 'gpuAero' : 'gpu3')
}

function assemble(models, size) {
  const at = layoutOf(size)
  const { GPU, COOLER, RAM, PSU, BOARD } = size
  const middle = (at.glass + at.tray) / 2
  const parts = {}

  parts.CASE = new THREE.Group()
  parts.SIDE_PANEL = new THREE.Group()
  const shell = models[at.model].clone()
  const glass = []
  eachMesh(shell, (part) => part.userData.isGlass && glass.push(part))
  if (at.model === 'case') dressFront(shell, size.CASE)
  if (size.CASE.color === '화이트')
    eachMesh(shell, (part) => {
      const key = Object.keys(WHITE_MATERIALS).find((name) => part.material === CASE_MATERIALS[name]) ?? WHITE_PARTS[part.name.split('_')[0]]
      if (key && !part.userData.isGlass) part.material = WHITE_MATERIALS[key]
    })
  shell.scale.set(...at.scale)
  parts.CASE.add(shell)
  const pane = new THREE.Group()
  pane.scale.set(...at.scale)
  for (const part of glass) {
    part.material = MATERIALS.glass
    part.castShadow = false
    pane.add(part)
  }
  parts.SIDE_PANEL.add(pane)

  const { origin: corner, scale: [thick, tall, deep] } = BOARDS[at.boardModel]
  parts.BOARD = fit(
    at.isCut ? cutBoard(models[at.boardModel]) : models[at.boardModel],
    at.isCut ? [corner[0], CUT_MM / 1000, corner[2]] : corner,
    [V(0, 0, 1), V(0, 1, 0), V(-1, 0, 0)],
    [thick, tall * at.ky, deep * at.kz],
  )
  if (at.boardModel === 'boardCovered' && BOARD.color !== '화이트') eachMesh(parts.BOARD, (piece) => (piece.material = BLACK_BOARD[piece.material.name] ?? piece.material))
  parts.BOARD.position.set(at.tray - 6, at.boardY, at.rear + 3)

  parts.CPU = unit(models.cpu, [5, 40, 40], [at.face + 2.5, at.socket.y, at.socket.z])

  parts.RAM = new THREE.Group()
  const slots = BOARD.ramSlots === 2 ? [1, 3] : [1, 3, 0, 2] // 보드 모델은 4칸이다. 2개면 2·4번 칸에 꽂는다
  for (const slot of slots.slice(0, RAM.sticks)) {
    const stick = ramStick(RAM)
    stick.position.set(at.tray - 10, at.ram[0], at.rear + 3 + at.ram[1] + at.ram[2] * slot)
    stick.scale.y = Math.min(1, at.ky * 1.05)
    parts.RAM.add(stick)
  }

  if (COOLER.type === 'LIQUID') {
    // 직접 적은 쿨러는 팬 수가 이상할 수 있다. 1~3개가 아니면 기본값으로 그린다
    const radiatorMm = ([1, 2, 3].includes(COOLER.radFans) ? COOLER.radFans : DEFAULTS.COOLER.radFans) * 120
    parts.RADIATOR = radiator(radiatorMm)
    parts.RADIATOR.position.set(middle, at.top - 16, at.rear + 10 + radiatorMm / 2)
    parts.COOLER = pump()
    const outlet = parts.RADIATOR.position.clone().sub(at.socket)
    for (const side of [-1, 1])
      tube(
        [V(-36, side * 14, 30), V(-40, side * 14 + 12, 55), V(outlet.x + side * 18, outlet.y - 60, 40), V(outlet.x + side * 18, outlet.y - 12, outlet.z - radiatorMm / 2 + 8)],
        5.5,
        MATERIALS.tube,
        parts.COOLER,
      )
  } else parts.COOLER = airCooler(COOLER)
  if (COOLER.color === '화이트')
    for (const part of [parts.COOLER, parts.RADIATOR]) if (part) eachMesh(part, (piece) => (piece.material = WHITE_COOLER.get(piece.material) ?? piece.material))
  parts.COOLER.position.copy(at.socket)

  // 브래킷 쪽 모서리가 슬롯 높이에, 끝이 뒤판에 닿게 둔다
  const gpuModel = gpuModelOf(GPU)
  const { origin, axes, size: gpuSize } = GPUS[gpuModel]
  parts.GPU = fit(models[gpuModel], origin, axes, [GPU.heightMm / gpuSize[0], GPU.thickMm / gpuSize[1], GPU.lengthMm / gpuSize[2]])
  // AERO 모델은 원래 흰색이다
  if (GPU.color === '화이트' && gpuModel !== 'gpuAero') eachMesh(parts.GPU, (piece) => (piece.material = whiten(piece.material)))
  parts.GPU.position.set(at.gpuX, at.slotY, at.rear)

  parts.PSU = new THREE.Group()
  parts.PSU.add(unit(models.psu, [150, at.psu.thick, PSU.lengthMm], [0, 0, 0]))
  if (at.psu.isUpright) parts.PSU.rotation.z = -Math.PI / 2
  parts.PSU.position.set(...at.psu.center, at.rear + 4 + PSU.lengthMm / 2)

  const root = new THREE.Group()
  for (const part of Object.values(parts)) {
    part.userData.home = part.position.clone()
    root.add(part)
  }
  return { root, parts, at }
}

// ---------- 걸린 곳 표시 ----------

// 부품이 넘친 자리. actual과 limit은 API가 준 값이고, 여기서는 그 값을 장면 위치로만 옮긴다
function overlapBox({ check, actual, limit }, size, at) {
  const { GPU, COOLER } = size
  const gpuBottom = at.slotY - GPU.thickMm
  const middle = (at.glass + at.tray) / 2
  const [psuX, psuY] = at.psu.center
  const [psuWide, psuTall] = at.psu.isUpright ? [at.psu.thick, 150] : [150, at.psu.thick]
  const boxes = {
    GPU_LENGTH: () => [V(at.gpuX - GPU.heightMm, gpuBottom, at.rear + limit), V(at.gpuX, at.slotY, at.rear + actual)],
    GPU_HEIGHT: () => [V(at.face - actual, gpuBottom, at.rear + GPU.lengthMm / 2 - 25), V(at.face - limit, at.slotY, at.rear + GPU.lengthMm / 2 + 25)],
    GPU_THICKNESS: () => [V(at.gpuX - GPU.heightMm, at.slotY - actual, at.rear), V(at.gpuX, at.slotY - limit, at.rear + GPU.lengthMm)],
    COOLER_HEIGHT: () => [
      V(at.face - actual, at.socket.y - COOLER.widthMm / 2, at.socket.z - COOLER.depthMm / 2),
      V(at.face - limit, at.socket.y + COOLER.widthMm / 2, at.socket.z + COOLER.depthMm / 2),
    ],
    PSU_LENGTH: () => [V(psuX - psuWide / 2, psuY - psuTall / 2, at.rear + 4 + limit), V(psuX + psuWide / 2, psuY + psuTall / 2, at.rear + 4 + actual)],
    RADIATOR_MOUNT: () => [V(middle - 60, at.top - 55, at.rear + 10 + limit), V(middle + 60, at.top, at.rear + 10 + actual)],
  }
  return boxes[check] && new THREE.Box3(...boxes[check]())
}

// 겹친 mm가 없는 불가(소켓, 램 종류, 전력 등)는 그 부품을 통째로 표시한다
const WHOLE_PART = {
  BOARD_SIZE: 'BOARD',
  SOCKET: 'CPU',
  RAM_TYPE: 'RAM',
  RADIATOR_MOUNT: 'RADIATOR',
  PSU_POWER: 'PSU',
  COOLER_POWER: 'COOLER',
}

function markOf(issue, { parts, at }, size) {
  const hasOverlap = issue.over > 0 && issue.unit === 'mm' && issue.limit != null
  let area = hasOverlap ? overlapBox(issue, size, at) : undefined
  const part = parts[WHOLE_PART[issue.check]]
  if (!area && issue.verdict === 'FAIL' && part) area = new THREE.Box3().setFromObject(part)
  if (!area) return
  const color = issue.verdict === 'FAIL' ? 0xd93b30 : 0xe0961f
  const extent = area.getSize(V())
  const geometry = new THREE.BoxGeometry(extent.x, extent.y, extent.z)
  const mark = new THREE.Mesh(geometry, new THREE.MeshBasicMaterial({ color, transparent: true, opacity: 0.45, depthTest: false, toneMapped: false }))
  mark.add(new THREE.LineSegments(new THREE.EdgesGeometry(geometry), new THREE.LineBasicMaterial({ color, depthTest: false, toneMapped: false })))
  mark.renderOrder = 10
  area.getCenter(mark.position)
  if (hasOverlap) {
    const element = document.createElement('div')
    element.className = `check-mm check-mm-${issue.verdict.toLowerCase()}`
    element.textContent = `${issue.over}${issue.unit}`
    const label = new CSS2DObject(element)
    label.position.set(0, extent.y / 2 + 14, 0)
    mark.add(label)
  }
  return mark
}

// ---------- 화면 ----------

const INSIDE_LIGHT = 90000
const INSIDE_LIGHT_ON = 190000 // 조립을 마치고 전원이 켜졌을 때

function studio(stage) {
  const renderer = new THREE.WebGLRenderer({ antialias: true }) // WebGL을 못 쓰면 여기서 오류가 난다
  renderer.setPixelRatio(Math.min(devicePixelRatio, 2))
  renderer.toneMapping = THREE.NeutralToneMapping
  renderer.toneMappingExposure = 0.95
  renderer.shadowMap.enabled = true
  renderer.shadowMap.type = THREE.PCFShadowMap // radius로 가장자리를 풀 수 있는 종류
  renderer.shadowMap.autoUpdate = false // 부품이 움직일 때만 다시 그린다
  const labels = new CSS2DRenderer()
  labels.domElement.className = 'check-labels'
  stage.append(renderer.domElement, labels.domElement)

  const scene = new THREE.Scene()
  const backdrop = document.createElement('canvas')
  backdrop.width = 8
  backdrop.height = 256
  const paint = backdrop.getContext('2d')
  const gradient = paint.createLinearGradient(0, 0, 0, 256)
  gradient.addColorStop(0, '#eef0f3')
  gradient.addColorStop(0.62, '#dfe2e7')
  gradient.addColorStop(1, '#d3d7dd')
  paint.fillStyle = gradient
  paint.fillRect(0, 0, 8, 256)
  scene.background = new THREE.CanvasTexture(backdrop)
  scene.background.colorSpace = THREE.SRGBColorSpace
  const generator = new THREE.PMREMGenerator(renderer)
  scene.environment = generator.fromScene(new RoomEnvironment(), 0.04).texture
  scene.environmentIntensity = 0.5
  generator.dispose()
  const key = new THREE.DirectionalLight(0xfffaf2, 3.4)
  key.position.set(-900, 1050, -300)
  key.castShadow = true
  key.shadow.mapSize.set(2048, 2048)
  Object.assign(key.shadow.camera, { left: -500, right: 500, top: 500, bottom: -500, near: 100, far: 3000 })
  key.shadow.bias = -0.0005
  key.shadow.normalBias = 0.5
  key.shadow.radius = 3
  const rim = new THREE.DirectionalLight(0xffffff, 0.8)
  rim.position.set(700, 500, -900)
  const inside = new THREE.PointLight(0xffffff, INSIDE_LIGHT, 900)
  inside.castShadow = true
  inside.shadow.mapSize.set(1024, 1024)
  inside.shadow.bias = -0.002
  inside.shadow.normalBias = 1
  inside.shadow.radius = 4
  inside.shadow.camera.near = 5
  const floor = new THREE.Mesh(new THREE.CircleGeometry(3000, 64), new THREE.ShadowMaterial({ opacity: 0.34 }))
  // 케이스 안 조명의 그림자는 바닥에 그리지 않는다. 바깥까지 크게 번져 어색하다
  floor.material.onBeforeCompile = (shader) => {
    const mask = THREE.ShaderChunk.shadowmask_pars_fragment.replaceAll('NUM_POINT_LIGHT_SHADOWS', '0')
    shader.fragmentShader = shader.fragmentShader.replace('#include <shadowmask_pars_fragment>', mask)
  }
  floor.rotation.x = -Math.PI / 2
  floor.position.y = -8
  floor.receiveShadow = true
  floor.userData.isFloor = true
  scene.add(key, rim, inside, floor)

  const camera = new THREE.PerspectiveCamera(28, 1, 10, 9000)
  const controls = new OrbitControls(camera, renderer.domElement)
  controls.enableDamping = true
  controls.minDistance = 300
  controls.maxDistance = 3500
  controls.maxPolarAngle = 1.62
  const effects = createEffects({ renderer, scene, camera, key })
  return { renderer, labels, scene, camera, controls, inside, effects }
}

// 부품 목록에 넣을 작은 그림. 보는 방향은 시안과 같다
const ANGLES = {
  CASE: [-1, 0.45, 0.9],
  BOARD: [-1, 0.18, 0.3],
  GPU: [-0.9, -0.55, 0.8],
  COOLER: [-1, 0.35, 1],
  RAM: [-0.35, 0.25, 1],
  PSU: [-1, 0.55, 0.9],
  CPU: [-1, 0.7, 0.5],
  STORAGE: [0.3, 1, 0.6],
}

function takePictures({ renderer, scene }, parts) {
  const camera = new THREE.PerspectiveCamera(24, 54 / 40, 1, 30000)
  const { background } = scene
  const floor = scene.children.find((child) => child.userData.isFloor)
  floor.visible = false
  scene.background = new THREE.Color(0xf4f5f7)
  renderer.setSize(108, 80, false)
  const pictures = {}
  for (const [kind, angle] of Object.entries(ANGLES)) {
    const part = kind === 'STORAGE' ? ssd() : parts[kind]
    const { parent } = part
    scene.add(part)
    part.visible = true
    const area = new THREE.Box3().setFromObject(part)
    const center = area.getCenter(V())
    camera.position.copy(center).addScaledVector(V(...angle).normalize(), area.getSize(V()).length() * 1.85)
    camera.lookAt(center)
    renderer.shadowMap.needsUpdate = true
    renderer.render(scene, camera)
    pictures[kind] = renderer.domElement.toDataURL()
    if (parent) parent.add(part)
    else scene.remove(part)
  }
  scene.background = background
  floor.visible = true
  return pictures
}

const wait = (ms) => new Promise((resolve) => setTimeout(resolve, ms))

/**
 * @param check 간섭 확인 API의 답 (API 초안 3-5)
 * @param steps 조립 순서. 이름은 API의 step과 같고 맨 앞에 CASE가 있다
 * @param covered 왼쪽 판정 상자가 가리는 폭(px). 그만큼 케이스를 오른쪽으로 민다
 */
export async function openScene(stage, check, steps, covered) {
  const view = studio(stage)
  const { renderer, labels, scene, camera, controls, inside, effects } = view
  const isStill = matchMedia('(prefers-reduced-motion: reduce)').matches
  const size = withDefaults(check.dimensions)
  let isClosed = false
  let turn = 0 // 건너뛰거나 닫으면 앞서 재생하던 것을 멈춘다
  let assembly
  let isPowered = false
  let isFinished = false

  const resize = new ResizeObserver(() => {
    const { clientWidth: width, clientHeight: height } = stage
    if (!width || !height) return
    renderer.setSize(width, height)
    effects.setSize(width, height)
    labels.setSize(width, height)
    camera.aspect = width / height
    camera.updateProjectionMatrix()
    if (assembly) aim()
  })

  function close() {
    if (isClosed) return
    isClosed = true
    turn++
    resize.disconnect()
    controls.dispose()
    renderer.setAnimationLoop(null)
    effects.dispose()
    renderer.dispose()
    renderer.forceContextLoss()
    stage.replaceChildren()
  }

  function aim() {
    const { top, scale } = assembly.at
    const target = V(0, top * 0.5, 0)
    const distance = Math.max(top, scale[2] * 0.55) * 3.3 * Math.max(1, 1.1 / camera.aspect)
    const direction = V(-1, 0.42, 0.78).normalize()
    camera.position.copy(target).addScaledVector(direction, distance)
    if (stage.clientWidth > covered * 2) {
      const halfWidth = distance * Math.tan((camera.fov * Math.PI) / 360) * camera.aspect
      const right = V(0, 1, 0).cross(direction).normalize().multiplyScalar((-covered / stage.clientWidth) * halfWidth * 0.8)
      camera.position.add(right)
      target.add(right)
    }
    controls.target.copy(target)
    controls.update()
  }

  try {
    const models = await loadModels(shapeOf(size.CASE).model, boardModelOf(size.BOARD), gpuModelOf(size.GPU))
    assembly = assemble(models, size)
  } catch (error) {
    close()
    throw error
  }
  const { root, parts } = assembly
  const pictures = takePictures(view, parts)
  scene.add(root)
  effects.setRoom(assembly.at.room)
  inside.position.set(assembly.at.glass + 15, assembly.at.top - 125, assembly.at.room.max.z * 0.45)
  resize.observe(stage)
  const spinners = []
  eachMesh(root, (part) => part.userData.spins && spinners.push(part))
  renderer.setAnimationLoop(() => {
    if (isPowered && !isStill) for (const blades of spinners) blades.rotation.z += 0.25
    controls.update()
    effects.render()
    labels.render(scene, camera)
  })

  const marks = []
  function reset() {
    isFinished = false
    isPowered = false
    inside.intensity = INSIDE_LIGHT
    renderer.shadowMap.needsUpdate = true
    for (const part of Object.values(parts)) part.visible = false
    for (const mark of marks.splice(0)) {
      for (const label of mark.children) label.element?.remove()
      scene.remove(mark)
    }
  }
  reset()

  const last = check.stopAt ? steps.indexOf(check.stopAt) : steps.length - 1

  // 옆 유리 쪽에서 케이스 안으로 들어온다
  function slideIn(part, ms, mine) {
    const { home } = part.userData
    part.visible = true
    renderer.shadowMap.needsUpdate = true
    if (isStill) return
    return new Promise((resolve) => {
      const start = performance.now()
      function move(now) {
        if (turn !== mine) return resolve()
        const left = (1 - Math.min(1, Math.max(0, now - start) / ms)) ** 4
        part.position.set(home.x - 260 * left, home.y + 30 * left, home.z + 40 * left)
        renderer.shadowMap.needsUpdate = true
        if (left > 0) requestAnimationFrame(move)
        else resolve()
      }
      move(start)
    })
  }

  // 재생을 마쳤을 때와 건너뛰었을 때의 마지막 모습은 같다
  function finish() {
    if (isFinished || isClosed) return
    isFinished = true
    turn++
    for (const [step, part] of Object.entries(parts)) {
      part.visible = steps.indexOf(step) <= last
      part.position.copy(part.userData.home)
    }
    isPowered = !check.stopAt
    inside.intensity = isPowered ? INSIDE_LIGHT_ON : INSIDE_LIGHT
    renderer.shadowMap.needsUpdate = true
    root.updateMatrixWorld(true)
    for (const issue of check.issues.filter(({ step }) => steps.indexOf(step) <= last)) {
      const mark = markOf(issue, assembly, size)
      if (!mark) continue
      marks.push(mark)
      scene.add(mark)
    }
  }

  /** 끝까지 재생하면 true, 중간에 건너뛰거나 닫으면 false */
  async function play(stepMs, onStep) {
    const mine = ++turn
    reset()
    for (const step of steps.slice(0, last + 1)) {
      onStep(step)
      const pause = wait(stepMs)
      if (parts[step]) slideIn(parts[step], stepMs * 0.6, mine)
      if (step === 'POWER_ON' && !check.stopAt) isPowered = true
      await pause
      if (turn !== mine) return false
    }
    finish()
    return true
  }

  function showPanel(isShown) {
    parts.SIDE_PANEL.visible = isShown
    renderer.shadowMap.needsUpdate = true
  }

  function showOnly(kinds) {
    for (const [step, part] of Object.entries(parts)) {
      const kind = step === 'RADIATOR' ? 'COOLER' : step
      part.visible = kind === 'CASE' || kinds.includes(kind)
    }
    renderer.shadowMap.needsUpdate = true
  }

  return { play, finish, close, aim, showOnly, showPanel, pictures }
}
