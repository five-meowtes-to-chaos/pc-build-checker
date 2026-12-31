// 3D 장면의 틈새 그늘과 빛줄기. 느린 기기에서는 단계를 낮춰 끈다.
import * as THREE from 'three'
import { EffectComposer } from 'three/addons/postprocessing/EffectComposer.js'
import { GTAOPass } from 'three/addons/postprocessing/GTAOPass.js'
import { OutputPass } from 'three/addons/postprocessing/OutputPass.js'
import { FullScreenQuad, Pass } from 'three/addons/postprocessing/Pass.js'
import { RenderPass } from 'three/addons/postprocessing/RenderPass.js'

const FULL_SCREEN = 'varying vec2 vUv; void main() { vUv = uv; gl_Position = vec4(position.xy, 0.0, 1.0); }'

// 화면의 점마다 케이스 안을 앞에서 뒤로 짚어 가며, 그림자가 아닌 곳의 빛만 더한다
const BEAM = `
#include <packing>
varying vec2 vUv;
uniform sampler2D tDepth, tShadow;
uniform mat4 toWorld, toShadow;
uniform vec3 eye, boxMin, boxMax;
uniform float density;
const int STEPS = 24;
void main() {
  vec4 point = toWorld * vec4(vec3(vUv, texture2D(tDepth, vUv).x) * 2.0 - 1.0, 1.0);
  vec3 ray = point.xyz / point.w - eye;
  float end = length(ray);
  ray /= end;
  vec3 a = (boxMin - eye) / ray, b = (boxMax - eye) / ray;
  vec3 near = min(a, b), far = max(a, b);
  float from = max(max(near.x, near.y), max(near.z, 0.0));
  float to = min(min(far.x, far.y), min(far.z, end));
  float light = 0.0;
  if (to > from) {
    float stride = (to - from) / float(STEPS);
    float jitter = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    for (int i = 0; i < STEPS; i++) {
      vec4 seen = toShadow * vec4(eye + ray * (from + stride * (float(i) + jitter)), 1.0);
      // 빛이 오는 쪽에서 본 자리마다 세기를 달리해 줄기로 나뉘어 보이게 한다
      float shaft = pow(0.5 + 0.5 * cos(seen.x * 34.0 + 0.6), 7.0) * (0.65 + 0.35 * cos(seen.x * 13.0));
      light += shaft * step(seen.z - 0.0015, unpackRGBAToDepth(texture2D(tShadow, seen.xy))) * stride;
    }
  }
  gl_FragColor = vec4(vec3(1.0 - exp(-light * density)), 1.0);
}`

// 작은 크기로 구한 빛을 가로, 세로로 한 번씩 펴고 원래 그림에 얹는다
const BLUR = `
varying vec2 vUv;
uniform sampler2D tBeam;
uniform vec2 offset;
void main() {
  float light = 0.0, total = 0.0;
  for (int i = -4; i <= 4; i++) {
    float weight = exp(-float(i * i) / 10.0);
    light += texture2D(tBeam, vUv + float(i) * offset).r * weight;
    total += weight;
  }
  gl_FragColor = vec4(vec3(light / total), 1.0);
}`

const BLEND = `
varying vec2 vUv;
uniform sampler2D tDiffuse, tBeam;
uniform vec3 color;
void main() {
  vec4 base = texture2D(tDiffuse, vUv);
  gl_FragColor = vec4(mix(base.rgb, color, texture2D(tBeam, vUv).r), base.a);
}`

const material = (fragmentShader, uniforms) => new THREE.ShaderMaterial({ vertexShader: FULL_SCREEN, fragmentShader, uniforms })
const BEAM_SCALE = 3 // 화면의 1/3 크기로 계산한다

class BeamPass extends Pass {
  constructor(camera, light, depthTexture) {
    super()
    this.camera = camera
    this.light = light
    this.target = new THREE.WebGLRenderTarget(1, 1)
    this.spare = new THREE.WebGLRenderTarget(1, 1)
    this.quad = new FullScreenQuad()
    this.beam = material(BEAM, {
      tDepth: { value: depthTexture },
      tShadow: { value: null },
      toWorld: { value: new THREE.Matrix4() },
      toShadow: { value: light.shadow.matrix },
      eye: { value: camera.position },
      boxMin: { value: new THREE.Vector3() },
      boxMax: { value: new THREE.Vector3() },
      density: { value: 0.0013 },
    })
    this.blur = material(BLUR, { tBeam: { value: null }, offset: { value: new THREE.Vector2() } })
    this.blend = material(BLEND, { tDiffuse: { value: null }, tBeam: { value: this.target.texture }, color: { value: new THREE.Color(1, 0.99, 0.97) } })
  }

  setSize(width, height) {
    for (const target of [this.target, this.spare]) target.setSize(Math.ceil(width / BEAM_SCALE), Math.ceil(height / BEAM_SCALE))
  }

  draw(renderer, material, target) {
    renderer.setRenderTarget(target)
    this.quad.material = material
    this.quad.render(renderer)
  }

  render(renderer, writeBuffer, readBuffer) {
    const { uniforms } = this.beam
    uniforms.tShadow.value = this.light.shadow.map?.texture ?? null
    uniforms.toWorld.value.multiplyMatrices(this.camera.matrixWorld, this.camera.projectionMatrixInverse)
    this.draw(renderer, this.beam, this.target)
    const { width, height } = this.target
    for (const [from, to, x, y] of [
      [this.target, this.spare, 1 / width, 0],
      [this.spare, this.target, 0, 1 / height],
    ]) {
      this.blur.uniforms.tBeam.value = from.texture
      this.blur.uniforms.offset.value.set(x, y)
      this.draw(renderer, this.blur, to)
    }
    this.blend.uniforms.tDiffuse.value = readBuffer.texture
    this.draw(renderer, this.blend, this.renderToScreen ? null : writeBuffer)
  }

  dispose() {
    for (const used of [this.target, this.spare, this.beam, this.blur, this.blend, this.quad]) used.dispose()
  }
}

// 유리와 표시 상자는 그늘을 만들지 않는다. 바닥은 투명 재질이지만 케이스가 닿은 자국이 필요해서 남긴다
class ShadePass extends GTAOPass {
  // 그늘은 흐려서 반 크기로 계산해도 티가 나지 않는다
  setSize(width, height) {
    super.setSize(Math.ceil(width / 2), Math.ceil(height / 2))
  }

  overrideVisibility() {
    super.overrideVisibility()
    this.scene.traverse((object) => {
      if (object.isMesh && object.material.transparent && !object.userData.isFloor) object.visible = false
    })
  }
}

const SLOW_MS = 40 // 초당 25장
const WARM_UP = 90
const SAMPLES = 40

/** level 2 = 그늘과 빛줄기, 1 = 그늘만, 0 = 효과 없음 */
export function createEffects({ renderer, scene, camera, key }) {
  const composer = new EffectComposer(renderer, new THREE.WebGLRenderTarget(1, 1, { type: THREE.HalfFloatType, samples: 4 }))
  const shade = new ShadePass(scene, camera, 1, 1)
  shade.updateGtaoMaterial({ radius: 45, distanceExponent: 1.4, thickness: 30, scale: 1.25, samples: 16 })
  shade.updatePdMaterial({ lumaPhi: 10, depthPhi: 2, normalPhi: 3, radius: 6, rings: 2, samples: 16 })
  const beam = new BeamPass(camera, key, shade.depthTexture)
  const passes = [new RenderPass(scene, camera), shade, beam, new OutputPass()]
  for (const pass of passes) composer.addPass(pass)

  let level = 2
  let before = 0
  let frames = 0
  let spent = 0
  let wasLong = false

  // 처음 몇 장은 준비 시간이라 빼고, 평균이 느리면 한 단계 낮춘다.
  // 창이 가려져 쉰 시간은 세지 않는다. 0.5초를 넘는 간격이 이어지면 쉰 것이 아니라 느린 것이다
  function watch() {
    const now = performance.now()
    const took = now - before
    before = now
    const isPause = took > 500 && !wasLong
    wasLong = took > 500
    if (!level || isPause) return
    // 부품이 움직이는 동안은 그림자를 매번 다시 그려서 원래 느리다
    if (renderer.shadowMap.needsUpdate) {
      frames = spent = 0
      return
    }
    if (++frames <= WARM_UP) return
    spent += took
    if (frames < WARM_UP + SAMPLES) return
    if (spent / SAMPLES > SLOW_MS) setLevel(level - 1)
    frames = spent = 0
  }

  function setLevel(next) {
    level = next
    beam.enabled = level === 2
  }

  return {
    setSize(width, height) {
      composer.setPixelRatio(renderer.getPixelRatio())
      composer.setSize(width, height)
    },
    /** 빛줄기를 그릴 자리. 케이스 안이다 */
    setRoom(box) {
      beam.beam.uniforms.boxMin.value.copy(box.min)
      beam.beam.uniforms.boxMax.value.copy(box.max)
    },
    render() {
      watch()
      if (level) composer.render()
      else renderer.render(scene, camera)
    },
    dispose() {
      for (const pass of passes) pass.dispose()
      composer.dispose()
    },
  }
}
