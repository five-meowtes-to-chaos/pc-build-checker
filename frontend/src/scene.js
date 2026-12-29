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
import caseUrl from './models/cc_case.glb?url'
import gpu2Url from './models/cc_gpu2.glb?url'
import gpu3Url from './models/cc_gpu3.glb?url'
import cpuUrl from './models/cpu.glb?url'
import psuUrl from './models/psu.glb?url'

const V = (x = 0, y = 0, z = 0) => new THREE.Vector3(x, y, z)

// API가 치수를 모르면(null) 그림을 그리는 데만 쓰는 크기. 판정에는 쓰지 않는다
const DEFAULTS = {
  CASE: { heightMm: 450, gpuMaxMm: 360, coolerMaxMm: 165 },
  GPU: { lengthMm: 280, thickMm: 50, heightMm: 130 },
  COOLER: { type: 'AIR', widthMm: 125, depthMm: 92, heightMm: 155 },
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
  glass: PM({ color: 0xf4f7fa, roughness: 0.05, transparent: true, opacity: 0.14, depthWrite: false, envMapIntensity: 2, side: THREE.DoubleSide }),
  tube: PM({ color: 0x17191c, roughness: 0.7 }),
  nickel: PM({ color: 0xd9d8d4, metalness: 1, roughness: 0.18 }),
  body: PM({ color: 0x1e2125, metalness: 0.5, roughness: 0.42 }),
  blade: PM({ color: 0x1a1c20, roughness: 0.38, side: THREE.DoubleSide }),
  glow: PM({ color: 0xf4f8ff, emissive: 0xdce8ff, emissiveIntensity: 0.9, roughness: 0.3 }),
  gold: PM({ color: 0xd3ad5c, metalness: 1, roughness: 0.3 }),
}

// ---------- 모델 불러오기 ----------

const URLS = { case: caseUrl, board: boardUrl, gpu3: gpu3Url, gpu2: gpu2Url, psu: psuUrl, cpu: cpuUrl }
let loading

function eachMesh(root, visit) {
  root.traverse((object) => object.isMesh && visit(object))
}

function prepare(models) {
  for (const model of Object.values(models)) eachMesh(model, (mesh) => (mesh.castShadow = mesh.receiveShadow = true))
  // 실제 제품 로고와 글자는 보이지 않게 한다. 면 두 장짜리 그림은 로고 스티커다
  eachMesh(models.gpu3, (mesh) => {
    const isDecal = mesh.material.map && (mesh.geometry.index?.count ?? mesh.geometry.attributes.position.count) <= 6
    if (isDecal || /logo|geforce|gfrtx/i.test(mesh.material.name)) mesh.visible = false
  })
  eachMesh(models.gpu2, (mesh) => {
    if (/^Text/i.test(mesh.name)) mesh.visible = false
  })
  eachMesh(models.case, (mesh) => {
    if (/glass/i.test(mesh.name)) mesh.userData.isGlass = true
    else if (mesh.material.color.getHex() === 0) {
      // 원본은 새까만 색이라 회색 단계를 준다
      mesh.material = mesh.material.clone()
      mesh.material.color.set(/fan/.test(mesh.name) ? 0x1c1f22 : /inside/.test(mesh.name) ? 0x353a40 : 0x1f2226)
      mesh.material.metalness = 0.25
      mesh.material.roughness = 0.6
    }
  })
  for (const name of ['psu', 'cpu'])
    eachMesh(models[name], (mesh) => {
      mesh.material = MATERIALS[mesh.material.name.replace(/\.\d+$/, '')] ?? mesh.material
    })
  return models
}

function loadModels() {
  const loader = new GLTFLoader().setMeshoptDecoder(MeshoptDecoder)
  loading ??= Promise.all(Object.entries(URLS).map(async ([name, url]) => [name, (await loader.loadAsync(url)).scene]))
    .then((entries) => prepare(Object.fromEntries(entries)))
    .catch((error) => {
      loading = undefined // 다음에 열 때 다시 불러온다
      throw error
    })
  return loading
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

function airCooler({ widthMm: width, depthMm: depth, heightMm: height }) {
  const group = new THREE.Group()
  const fanThick = Math.min(25, depth / 2)
  const finDepth = depth - fanThick - 2
  const finZ = -depth / 2 + finDepth / 2
  const top = -(height - 5)
  const bottom = -Math.max(Math.min(30, height / 2), height - 128)
  mesh(box(8, 42, 42, 1.5), MATERIALS.nickel, [-4, 0, 0], group)
  mesh(box(5, 78, 14, 1.5), MATERIALS.body, [-10, 0, 0], group)
  stack(box(0.45, width, finDepth), MATERIALS.fin, Math.floor((bottom - top) / 2.3), 2.3, 'x', V(top, 0, finZ), group)
  mesh(box(3, width - 6, finDepth - 4, 1.2), MATERIALS.panel, [top - 1.5, 0, finZ], group)
  for (const [i, z] of [-12, 0, 12].entries()) {
    const y = width * 0.2 + i * width * 0.08
    const pipe = finZ + z
    tube(
      [V(top - 5, -y, pipe), V(bottom, -y, pipe), V(-16, -y * 0.8, pipe), V(-6, -y * 0.35, z * 0.4), V(-6, y * 0.35, z * 0.4), V(-16, y * 0.8, pipe), V(bottom, y, pipe), V(top - 5, y, pipe)],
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

function ramStick(height) {
  const group = new THREE.Group()
  mesh(box(height - 2, 133, 1.2), MATERIALS.pcb, [-(height - 2) / 2, 0, 0], group)
  mesh(box(4, 120, 1.3), MATERIALS.gold, [-1, 0, 0], group)
  for (const side of [-1, 1]) {
    mesh(box(height - 6, 133, 1.6, 0.6), MATERIALS.body, [-(4 + (height - 6) / 2), 0, side * 1.6], group)
    mesh(box(3, 128, 0.6, 0.2), MATERIALS.metal, [-(height - 5), 0, side * 2.5], group)
  }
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

// 케이스 모델 안에서 잰 값: 뒤판 안쪽 z=-0.256, 앞 팬 뒷면 z=0.210, 보드 판 x=0.116, 옆 유리 안쪽 x=-0.135.
// 뒤판에서 앞 팬까지가 그래픽카드 최대 길이, CPU 윗면에서 옆 유리까지가 쿨러 최대 높이가 되게 늘린다
function layoutOf({ CASE, BOARD }) {
  const scale = [(CASE.coolerMaxMm + 20) / 0.251, CASE.heightMm / 0.571, CASE.gpuMaxMm / 0.466]
  const [boardHeight, boardDepth] = BOARD_SIZES[BOARD.formFactor] ?? BOARD_SIZES.ATX
  // 낮은 케이스에서 보드가 윗면을 뚫고 나오지 않게 한다. 보드 크기 판정(BOARD_SIZE)은 API가 한다
  const ky = Math.min(boardHeight, 0.375 * scale[1]) / 305
  const kz = boardDepth / 244
  const tray = 0.116 * scale[0]
  const rear = -0.256 * scale[2]
  const boardY = 0.172 * scale[1]
  const face = tray - 20
  return {
    scale,
    ky,
    kz,
    tray,
    rear,
    boardY,
    face,
    front: 0.21 * scale[2],
    glass: -0.135 * scale[0],
    floor: 0.03 * scale[1],
    psuHeight: Math.min(86, 0.092 * scale[1]), // 낮은 케이스에서 파워 덮개 위로 나오지 않게 한다. 파워 높이는 판정하지 않는다
    top: 0.552 * scale[1],
    socket: V(face, boardY + 204 * ky, rear + 3 + 139 * kz),
    slotY: boardY + 122 * ky + 4,
    gpuX: tray - 14,
  }
}

function assemble(models, size, radiatorMm) {
  const at = layoutOf(size)
  const { GPU, COOLER, RAM, PSU, BOARD } = size
  const middle = (at.glass + at.tray) / 2
  const parts = {}

  parts.CASE = new THREE.Group()
  parts.SIDE_PANEL = new THREE.Group()
  const shell = models.case.clone()
  const glass = []
  eachMesh(shell, (part) => part.userData.isGlass && glass.push(part))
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

  parts.BOARD = fit(models.board, [-2.11, -2.057, 0.098], [V(0, 0, 1), V(0, 1, 0), V(-1, 0, 0)], [94.4, 94.4 * at.ky, 94 * at.kz])
  parts.BOARD.position.set(at.tray - 6, at.boardY, at.rear + 3)

  parts.CPU = unit(models.cpu, [5, 40, 40], [at.face + 2.5, at.socket.y, at.socket.z])

  parts.RAM = new THREE.Group()
  const slots = BOARD.ramSlots === 2 ? [1, 3] : [1, 3, 0, 2] // 보드 모델은 4칸이다. 2개면 2·4번 칸에 꽂는다
  for (const slot of slots.slice(0, RAM.sticks)) {
    const stick = ramStick(RAM.heightMm)
    stick.position.set(at.tray - 10, at.boardY + 208.5 * at.ky, at.rear + 3 + (192.6 + 10.07 * slot) * at.kz)
    stick.scale.y = Math.min(1, at.ky * 1.05)
    parts.RAM.add(stick)
  }

  if (COOLER.type === 'LIQUID') {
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
  parts.COOLER.position.copy(at.socket)

  // 브래킷 쪽 모서리가 슬롯 높이에, 끝이 뒤판에 닿게 둔다
  parts.GPU =
    GPU.lengthMm < 270
      ? fit(models.gpu2, [-94.5, 32.1, 61.1], [V(0, 0, 1), V(1, 0, 0), V(0, 1, 0)], [GPU.heightMm / 72.8, GPU.thickMm / 64.6, GPU.lengthMm / 192.6])
      : fit(models.gpu3, [-3.5, 0.479, 1.461], [V(0, 0, 1), V(0, -1, 0), V(1, 0, 0)], [GPU.heightMm / 2.942, GPU.thickMm / 1.068, GPU.lengthMm / 7.29])
  parts.GPU.position.set(at.gpuX, at.slotY, at.rear)

  parts.PSU = unit(models.psu, [150, at.psuHeight, PSU.lengthMm], [middle + 8, at.floor + 2 + at.psuHeight / 2, at.rear + 4 + PSU.lengthMm / 2])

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
  const boxes = {
    GPU_LENGTH: () => [V(at.gpuX - GPU.heightMm, gpuBottom, at.rear + limit), V(at.gpuX, at.slotY, at.rear + actual)],
    GPU_HEIGHT: () => [V(at.face - actual, gpuBottom, at.rear + GPU.lengthMm / 2 - 25), V(at.face - limit, at.slotY, at.rear + GPU.lengthMm / 2 + 25)],
    GPU_THICKNESS: () => [V(at.gpuX - GPU.heightMm, at.slotY - actual, at.rear), V(at.gpuX, at.slotY - limit, at.rear + GPU.lengthMm)],
    COOLER_HEIGHT: () => [
      V(at.face - actual, at.socket.y - COOLER.widthMm / 2, at.socket.z - COOLER.depthMm / 2),
      V(at.face - limit, at.socket.y + COOLER.widthMm / 2, at.socket.z + COOLER.depthMm / 2),
    ],
    PSU_LENGTH: () => [V(middle - 67, at.floor + 2, at.rear + 4 + limit), V(middle + 83, at.floor + 2 + at.psuHeight, at.rear + 4 + actual)],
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

function studio(stage) {
  const renderer = new THREE.WebGLRenderer({ antialias: true }) // WebGL을 못 쓰면 여기서 오류가 난다
  renderer.setPixelRatio(Math.min(devicePixelRatio, 2))
  renderer.toneMapping = THREE.NeutralToneMapping
  renderer.toneMappingExposure = 0.95
  renderer.shadowMap.enabled = true
  renderer.shadowMap.type = THREE.PCFSoftShadowMap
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
  scene.environmentIntensity = 0.9
  generator.dispose()
  const key = new THREE.DirectionalLight(0xffffff, 2.4)
  key.position.set(-900, 1000, 600)
  key.castShadow = true
  key.shadow.mapSize.set(2048, 2048)
  Object.assign(key.shadow.camera, { left: -500, right: 500, top: 500, bottom: -500, near: 100, far: 3000 })
  key.shadow.bias = -0.0005
  key.shadow.normalBias = 0.5
  const rim = new THREE.DirectionalLight(0xffffff, 0.8)
  rim.position.set(700, 500, -900)
  const inside = new THREE.PointLight(0xffffff, 200000, 900)
  inside.position.set(-120, 320, 80)
  const floor = new THREE.Mesh(new THREE.CircleGeometry(3000, 64), new THREE.ShadowMaterial({ opacity: 0.2 }))
  floor.rotation.x = -Math.PI / 2
  floor.position.y = -8
  floor.receiveShadow = true
  scene.add(key, rim, inside, floor)

  const camera = new THREE.PerspectiveCamera(28, 1, 10, 9000)
  const controls = new OrbitControls(camera, renderer.domElement)
  controls.enableDamping = true
  controls.minDistance = 300
  controls.maxDistance = 3500
  controls.maxPolarAngle = 1.62
  return { renderer, labels, scene, camera, controls, inside }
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
    renderer.render(scene, camera)
    pictures[kind] = renderer.domElement.toDataURL()
    if (parent) parent.add(part)
    else scene.remove(part)
  }
  scene.background = background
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
  const { renderer, labels, scene, camera, controls, inside } = view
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
    const models = await loadModels()
    // 라디에이터 크기는 dimensions에 없어서, 걸렸을 때만 그 값을 쓰고 아니면 240mm로 그린다
    const radiatorMm = check.issues.find((issue) => issue.check === 'RADIATOR_MOUNT')?.actual ?? 240
    assembly = assemble(models, size, radiatorMm)
  } catch (error) {
    close()
    throw error
  }
  const { root, parts } = assembly
  const pictures = takePictures(view, parts)
  scene.add(root)
  resize.observe(stage)
  const spinners = []
  eachMesh(root, (part) => part.userData.spins && spinners.push(part))
  renderer.setAnimationLoop(() => {
    if (isPowered && !isStill) for (const blades of spinners) blades.rotation.z += 0.25
    controls.update()
    renderer.render(scene, camera)
    labels.render(scene, camera)
  })

  const marks = []
  function reset() {
    isFinished = false
    isPowered = false
    inside.intensity = 200000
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
    if (isStill) return
    return new Promise((resolve) => {
      const start = performance.now()
      function move(now) {
        if (turn !== mine) return resolve()
        const left = (1 - Math.min(1, Math.max(0, now - start) / ms)) ** 4
        part.position.set(home.x - 260 * left, home.y + 30 * left, home.z + 40 * left)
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
    inside.intensity = isPowered ? 420000 : 200000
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
  }

  function showOnly(kinds) {
    for (const [step, part] of Object.entries(parts)) {
      const kind = step === 'RADIATOR' ? 'COOLER' : step
      part.visible = kind === 'CASE' || kinds.includes(kind)
    }
  }

  return { play, finish, close, aim, showOnly, showPanel, pictures }
}
