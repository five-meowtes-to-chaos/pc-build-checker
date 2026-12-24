/* 맞춤PC 3D 장면. 일반 스크립트라 file://로 열어도 읽힌다.
   index.html의 모듈 스크립트가 three.js를 넘겨 Scene3D(THREE, addons)로 쓴다.
   좌표(mm): x = 보드 쪽 +, 옆 유리 쪽 -. y = 위. z = 앞 +, 뒤 -.
   케이스·보드·3팬/2팬 그래픽카드는 Sketchfab CC BY 4.0 모델(출처는 CREDITS), 나머지는 직접 만든 틀이다.
   모양은 대표 모델이고 치수만 제품 값으로 맞춘다. */
window.Scene3D = function (THREE, X) {
  const { GLTFLoader, MeshoptDecoder, RoomEnvironment, RoundedBoxGeometry, mergeGeometries } = X;
  const V = (x = 0, y = 0, z = 0) => new THREE.Vector3(x, y, z);

  const CREDITS = [
    { what: '케이스', who: 'SzaBa', url: 'https://sketchfab.com/3d-models/corsair-4000d-pc-case-bc15e007d6634579bc0e8ffdf238e665' },
    { what: '메인보드', who: 'Igor.Jop', url: 'https://sketchfab.com/3d-models/x570-prime-motherboard-hq-pbr-25b3659935774b1e9d73d8954be065d8' },
    { what: '3팬 그래픽카드', who: 'M E U', url: 'https://sketchfab.com/3d-models/msi-geforce-rtx-3080-gaming-x-trio-now-free-e5356746dcec48f9868164bb9674ab9a' },
    { what: '2팬 그래픽카드', who: 'DatSketch', url: 'https://sketchfab.com/3d-models/nvidia-geforce-rtx-3070-updated-29da4e10eb6c427cb72f3ebdf822f89e' },
  ];

  /* ───────── 재질: 직접 만든 틀은 재질 이름 앞부분으로 바꿔 끼운다 ───────── */
  const PM = o => new THREE.MeshPhysicalMaterial(o);
  const LIB = {
    black: {
      dark: PM({ color: 0x1c1f23, metalness: 0.35, roughness: 0.48 }),
      panel: PM({ color: 0x2b2f35, metalness: 0.6, roughness: 0.36, clearcoat: 0.3, clearcoatRoughness: 0.4 }),
      fan: PM({ color: 0x15171a, roughness: 0.55 }),
    },
    white: {
      dark: PM({ color: 0xe6e8eb, metalness: 0.05, roughness: 0.5 }),
      panel: PM({ color: 0xf3f4f6, metalness: 0.1, roughness: 0.4, clearcoat: 0.3 }),
      fan: PM({ color: 0xeef0f2, roughness: 0.45 }),
    },
    metal: PM({ color: 0xc8ccd1, metalness: 1, roughness: 0.26 }),
    fin: PM({ color: 0xb9bec5, metalness: 1, roughness: 0.36 }),
    pcb: PM({ color: 0x16191c, roughness: 0.62 }),
    accent: PM({ color: 0xffffff, emissive: 0xe4eeff, emissiveIntensity: 1.1, roughness: 0.4 }),
    glass: PM({ color: 0xf4f7fa, metalness: 0, roughness: 0.05, transparent: true, opacity: 0.14, depthWrite: false, envMapIntensity: 2, side: THREE.DoubleSide }),
    tube: { black: PM({ color: 0x17191c, roughness: 0.7 }), white: PM({ color: 0xe9ebee, roughness: 0.6 }) },
    plain: PM({ color: 0x1b1e22, metalness: 0.4, roughness: 0.45 }),
  };
  function restyle(root, white) {
    const set = white ? LIB.white : LIB.black;
    root.traverse(m => {
      if (!m.isMesh) return;
      const n = (m.material.name || '').replace(/\.\d+$/, '');
      m.material = set[n] || LIB[n] || m.material;
    });
  }

  /* ───────── 모델 불러오기 (models.js의 base64) ───────── */
  const loader = new GLTFLoader().setMeshoptDecoder(MeshoptDecoder);
  const NAMES = ['cc_case', 'cc_board', 'cc_gpu3', 'cc_gpu2', 'gpu_blower', 'psu', 'cpu'];
  let modelsP = null;
  function parse(n) {
    return new Promise((res, rej) => {
      const data = window.MODEL_DATA?.[n];
      if (!data) return rej(new Error(n + ' 모델 없음'));
      const bin = Uint8Array.from(atob(data), ch => ch.charCodeAt(0));
      loader.parse(bin.buffer, '', g => res([n, g.scene]), rej);
    });
  }
  function prep(T) {
    for (const o of Object.values(T)) o.traverse(m => { if (m.isMesh) { m.castShadow = m.receiveShadow = true; } });
    // 실제 제품 로고·글자는 지우거나 무늬 없는 재질로 덮는다
    T.cc_gpu3.traverse(m => {
      if (!m.isMesh) return;
      const decal = m.material.map && (m.geometry.index?.count ?? m.geometry.attributes.position.count) <= 6;   // 면 두 장짜리 스티커 = 로고
      if (decal || /logo|geforce|gfrtx/i.test(m.material.name)) m.visible = false;
    });
    T.cc_gpu2.traverse(m => { if (m.isMesh && /^Text/i.test(m.name)) m.visible = false; });
    T.cc_case.traverse(m => {
      if (!m.isMesh) return;
      if (/glass/i.test(m.name)) { m.userData.glass = true; return; }
      if (m.material.color.getHex() === 0) {   // 원본은 새까만 색이라 회색 단계를 준다
        m.material = m.material.clone();
        m.material.color.set(/fan/.test(m.name) ? 0x1c1f22 : /inside/.test(m.name) ? 0x353a40 : 0x1f2226);
        m.material.metalness = 0.25; m.material.roughness = 0.6;
      }
      if (/^fan/.test(m.name)) m.userData.fan = true;
    });
    return T;
  }
  const loadModels = () => (modelsP ??= Promise.all(NAMES.map(parse)).then(Object.fromEntries).then(prep));

  // 1x1x1 틀: 원점에 놓고 mm로 늘린다. 틀의 +x(보드에서 바깥)가 이 장면에선 -x라 x를 뒤집는다
  function unit(T, name, size, center, white) {
    const o = T[name].clone(true); restyle(o, white);
    o.scale.set(-size[0], size[1], size[2]); o.position.copy(center);
    return o;
  }
  // 모델 좌표의 점 p를 원점으로, 축을 돌려 mm로 늘린다 (팀 예시의 fit)
  function fit(o, p, ax, s) {
    const g = new THREE.Group(); g.add(o); g.matrixAutoUpdate = false;
    g.matrix.makeScale(...s).multiply(new THREE.Matrix4().makeBasis(...ax)).multiply(new THREE.Matrix4().makeTranslation(-p[0], -p[1], -p[2]));
    const w = new THREE.Group(); w.add(g); return w;
  }

  /* ───────── 배치: 케이스 모델을 판정 치수에 맞춰 늘린다 ─────────
     케이스 모델 안: 뒤판 안쪽 z=-0.256, 앞 팬 뒷면 z=0.210, 보드 판 x=0.116, 옆 유리 안쪽 x=-0.135
     → 뒤판~앞 팬 = 그래픽카드 허용 길이, 보드 소켓~옆 유리 = 쿨러 허용 높이가 되게 늘린다 */
  function layout(b) {
    const c = P.case[b.case], bd = P.board[b.board];
    const SX = (c.coolerMax + 20) / 0.251, SY = c.h / 0.571, SZ = c.gpuMax / 0.466;
    const L = { c, bd, SX, SY, SZ, rear: -0.256 * SZ, front: 0.210 * SZ, glass: -0.135 * SX, tray: 0.116 * SX,
      floor: 0.03 * SY, top: 0.552 * SY, by: 0.172 * SY, ky: bd.w / 305, kz: bd.h / 244 };
    L.face = L.tray - 20;                                     // 소켓 윗면 = 쿨러 바닥
    L.sock = V(L.face, L.by + 204 * L.ky, L.rear + 3 + 139 * L.kz);
    L.ramY = L.by + 208.5 * L.ky;
    L.ramZ = i => L.rear + 3 + (192.6 + 10.07 * i) * L.kz;
    L.slotY = L.by + 122 * L.ky + 4;
    L.gpuHome = V(L.tray - 14, L.slotY, L.rear);
    return L;
  }

  function tube(points, r, mat, tension = 0.35) {
    const curve = new THREE.CatmullRomCurve3(points, false, 'catmullrom', tension);
    const m = new THREE.Mesh(new THREE.TubeGeometry(curve, 64, r, 14, false), mat);
    m.castShadow = m.receiveShadow = true; return m;
  }

  /* ───────── 코드로 만드는 부품: 쿨러, 수랭, 램 ─────────
     모두 바깥(옆 유리) 방향이 -x. 원점은 보드에 닿는 면의 가운데 */
  const cache = new Map();
  const once = (k, f) => cache.get(k) ?? (cache.set(k, f()), cache.get(k));
  const box = (w, h, d, r = 0) => once(`b${w}|${h}|${d}|${r}`, () => r > 0.3 ? new RoundedBoxGeometry(w, h, d, 3, Math.min(r, w / 2 - 0.05, h / 2 - 0.05, d / 2 - 0.05)) : new THREE.BoxGeometry(w, h, d));
  const mesh = (geo, mat, x, y, z, parent) => { const m = new THREE.Mesh(geo, mat); m.position.set(x, y, z); m.castShadow = m.receiveShadow = true; parent?.add(m); return m; };
  const M = {
    nickel: PM({ color: 0xd9d8d4, metalness: 1, roughness: 0.18 }),
    alu: PM({ color: 0xc3c8ce, metalness: 1, roughness: 0.3 }),
    fin: { black: PM({ color: 0xb4bac1, metalness: 1, roughness: 0.34 }), white: PM({ color: 0xf1f2f4, metalness: 0.1, roughness: 0.42 }) },
    body: { black: PM({ color: 0x1e2125, metalness: 0.5, roughness: 0.42 }), white: PM({ color: 0xeceef1, metalness: 0.08, roughness: 0.45 }) },
    plastic: { black: PM({ color: 0x141619, roughness: 0.5 }), white: PM({ color: 0xf2f3f5, roughness: 0.42 }) },
    blade: { black: PM({ color: 0x1a1c20, roughness: 0.38, side: THREE.DoubleSide }), white: PM({ color: 0xf4f5f7, roughness: 0.35, side: THREE.DoubleSide }) },
    glow: PM({ color: 0xf4f8ff, emissive: 0xdce8ff, emissiveIntensity: 0.9, roughness: 0.3 }),
    gloss: PM({ color: 0x0d0e10, metalness: 0.2, roughness: 0.08, clearcoat: 1 }),
    cap: { black: PM({ color: 0x2a2d32, metalness: 0.85, roughness: 0.3 }), white: PM({ color: 0xf3f4f6, metalness: 0.1, roughness: 0.35, clearcoat: 0.4 }) },
    gold: PM({ color: 0xd3ad5c, metalness: 1, roughness: 0.3 }),
    pcb: PM({ color: 0x1a2a22, roughness: 0.6 }),
  };
  const tone = (o, white) => o[white ? 'white' : 'black'];

  // 팬: XY 평면, 바람이 +z로. 테두리 + 비틀린 날개 9장 + 허브
  function fanGeo(s, t) {
    return once(`fan${s}|${t}`, () => {
      const R = s / 2 - 2.5, r0 = s * 0.17, c = 7;
      const sh = new THREE.Shape(), h = s / 2;
      sh.moveTo(-h + c, -h); sh.lineTo(h - c, -h); sh.quadraticCurveTo(h, -h, h, -h + c); sh.lineTo(h, h - c); sh.quadraticCurveTo(h, h, h - c, h);
      sh.lineTo(-h + c, h); sh.quadraticCurveTo(-h, h, -h, h - c); sh.lineTo(-h, -h + c); sh.quadraticCurveTo(-h, -h, -h + c, -h);
      const hole = new THREE.Path(); hole.absarc(0, 0, R, 0, Math.PI * 2, true); sh.holes.push(hole);
      const frame = new THREE.ExtrudeGeometry(sh, { depth: t, bevelEnabled: true, bevelThickness: 0.8, bevelSize: 0.8, bevelSegments: 2, curveSegments: 48 });
      frame.translate(0, 0, -t / 2);
      const blades = [];
      for (let i = 0; i < 9; i++) {
        const a = i / 9 * Math.PI * 2, p = (r, d) => [r * Math.cos(a + d), r * Math.sin(a + d)];
        const b = new THREE.Shape();
        b.moveTo(...p(r0, -0.16));
        b.quadraticCurveTo(...p((r0 + R) / 2, -0.02), ...p(R - 1.5, 0.12));
        b.quadraticCurveTo(...p(R - 0.5, 0.36), ...p(R - 1.5, 0.58));
        b.quadraticCurveTo(...p((r0 + R) / 2, 0.42), ...p(r0, 0.26));
        b.lineTo(...p(r0, -0.16));
        const g = new THREE.ExtrudeGeometry(b, { depth: 1.1, bevelEnabled: false, curveSegments: 12 });
        g.translate(0, 0, -0.55);
        const mid = a + 0.2;
        g.applyMatrix4(new THREE.Matrix4().makeRotationAxis(V(Math.cos(mid), Math.sin(mid), 0), 0.5));
        blades.push(g);
      }
      const hub = new THREE.CylinderGeometry(r0 + 0.5, r0 + 0.5, t * 0.62, 40); hub.rotateX(Math.PI / 2);
      const cap = new THREE.CylinderGeometry(r0 * 0.72, r0 * 0.72, 0.6, 40); cap.rotateX(Math.PI / 2); cap.translate(0, 0, t * 0.31 + 0.3);
      return { frame, blades: mergeGeometries(blades), hub, cap };
    });
  }
  function fan(s, t, white) {
    const G = fanGeo(s, t), g = new THREE.Group();
    mesh(G.frame, tone(M.plastic, white), 0, 0, 0, g);
    mesh(G.blades, tone(M.blade, white), 0, 0, 0, g);
    mesh(G.hub, tone(M.plastic, white), 0, 0, 0, g);
    mesh(G.cap, white ? M.plastic.black : M.alu, 0, 0, 0, g);
    return g;
  }
  // 얇은 판을 한 축으로 촘촘히 (방열핀)
  function stack(geo, mat, n, step, axis, start, parent) {
    const im = new THREE.InstancedMesh(geo, mat, n), m4 = new THREE.Matrix4();
    for (let i = 0; i < n; i++) { const p = start.clone(); p[axis] += i * step; im.setMatrixAt(i, m4.makeTranslation(p.x, p.y, p.z)); }
    im.castShadow = im.receiveShadow = true; parent.add(im); return im;
  }

  function airCooler(co) {
    const g = new THREE.Group(), w = !!co.white, h = co.h, D = co.depth, fin = tone(M.fin, w), body = tone(M.body, w);
    mesh(box(8, 42, 42, 1.5), M.nickel, -4, 0, 0, g);                 // 바닥 접촉면
    mesh(box(5, 78, 14, 1.5), body, -10, 0, 0, g);                    // 고정 브래킷
    if (co.model === 'cooler_top') {                                  // 탑플로우: 판이 보드와 수직, 팬이 보드를 향해 분다
      const x0 = -22, x1 = -(h - 27), n = Math.floor(118 / 2.1);
      stack(box(x0 - x1, 118, 0.45), fin, n, 2.1, 'z', V((x0 + x1) / 2, 0, -59), g);
      [-36, -12, 12, 36].forEach((y, i) => {
        const xx = i % 2 ? -30 : -46;
        g.add(tube([V(-6, y * 0.4, -10), V(-6, y * 0.4, 10), V(-14, y, 22), V(xx, y, 30), V(xx, y, 60)], 3, M.nickel, 0.2));
        g.add(tube([V(-6, y * 0.4, -10), V(-14, y, -22), V(xx, y, -30), V(xx, y, -60)], 3, M.nickel, 0.2));
      });
      const f = fan(120, 25, w); f.rotation.y = -Math.PI / 2; f.position.set(-(h - 13), 0, 0); g.add(f);
      return g;
    }
    const twin = co.model === 'cooler_dual', fanT = 25;
    const sw = twin ? (D - fanT - 6) / 2 : D - fanT - 2;              // 핀 묶음 하나의 앞뒤 폭
    const zs = twin ? [-D / 2 + sw / 2, D / 2 - sw / 2] : [-D / 2 + sw / 2];
    const fz = twin ? 0 : D / 2 - fanT / 2;
    const xTop = -(h - 6), xBot = -Math.max(30, h - 128), n = Math.floor((xBot - xTop) / 2.3);
    zs.forEach(z => {
      stack(box(0.45, 124, sw), fin, n, 2.3, 'x', V(xTop, 0, z), g);
      mesh(box(3, 118, sw - 4, 1.2), tone(M.cap, w), xTop - 1.5, 0, z, g);             // 윗 덮개 (가장자리 핀이 보이게 조금 작게)
    });
    // 히트파이프: 바닥에서 나와 U자로 꺾여 핀을 관통, 덮개 위로 끝이 살짝 보인다
    const pipeZ = twin ? [-6, 0, 6] : [-12, 0, 12].map(z => z + zs[0]);
    const arms = twin ? zs : null, tips = [];
    pipeZ.forEach((pz, i) => {
      const y = (i - 1) * 16;
      if (twin) {
        g.add(tube([V(xTop - 5, y + 30, arms[0] + pz), V(xBot, y + 30, arms[0] + pz), V(-18, y + 30, arms[0] * 0.6 + pz), V(-6, y * 0.5, pz * 2), V(-18, y - 30, arms[1] * 0.6 + pz), V(xBot, y - 30, arms[1] + pz), V(xTop - 5, y - 30, arms[1] + pz)], 3, M.nickel, 0.2));
        tips.push([y + 30, arms[0] + pz], [y - 30, arms[1] + pz]);
      } else {
        const a = 26 + i * 10;
        g.add(tube([V(xTop - 5, -a, pz), V(xBot, -a, pz), V(-16, -a * 0.8, pz), V(-6, -a * 0.35, pz * 0.4), V(-6, a * 0.35, pz * 0.4), V(-16, a * 0.8, pz), V(xBot, a, pz), V(xTop - 5, a, pz)], 3, M.nickel, 0.2));
        tips.push([-a, pz], [a, pz]);
      }
    });
    const tipG = once('tip', () => { const c = new THREE.CylinderGeometry(3, 3, 2, 20); c.rotateZ(Math.PI / 2); return c; });
    tips.forEach(([y, z]) => mesh(tipG, M.nickel, xTop - 4, y, z, g));   // 덮개 위로 나온 파이프 끝
    const f = fan(120, fanT, w); f.position.set(xTop + 60, 0, fz); g.add(f);
    if (twin) { const f2 = fan(120, fanT, w); f2.position.set(xTop + 60, 0, D / 2 + fanT / 2); g.add(f2); }
    return g;
  }

  function pumpBlock(co) {
    const g = new THREE.Group(), w = !!co.white, body = tone(M.body, w), h = co.h;
    mesh(box(6, 78, 78, 8), body, -3, 0, 0, g);
    const cyl = new THREE.CylinderGeometry(33, 34, h - 10, 64); cyl.rotateZ(Math.PI / 2);
    mesh(cyl, body, -(h - 10) / 2 - 5, 0, 0, g);
    const ring = new THREE.TorusGeometry(31.5, 1.1, 10, 80); ring.rotateY(Math.PI / 2);
    mesh(ring, M.glow, -(h - 2.5), 0, 0, g);
    const capG = new THREE.CylinderGeometry(30, 30, 3, 64); capG.rotateZ(Math.PI / 2);
    mesh(capG, M.gloss, -(h - 1.5), 0, 0, g);
    [-14, 14].forEach(y => { const f = new THREE.CylinderGeometry(6.5, 6.5, 14, 24); f.rotateX(Math.PI / 2); mesh(f, M.nickel, -(h - 14), y, 37, g); });
    return g;
  }
  function radiatorPart(co) {
    const g = new THREE.Group(), w = !!co.white, big = co.rad === 360, len = big ? 397 : 315, wid = big ? 122 : 140;
    const fs = big ? 120 : 140, n = big ? 3 : 2, core = 27, body = tone(M.body, w);
    // 코어: 세로 날개를 촘촘히, 양 옆판, 위아래 물통
    stack(box(0.35, len - 46, core - 2), tone(M.body, w), Math.floor((wid - 10) / 1.6), 1.6, 'x', V(-wid / 2 + 5, 0, 0), g);
    [-1, 1].forEach(s => {
      mesh(box(4, len - 44, core, 1), body, s * (wid / 2 - 2), 0, 0, g);
      mesh(box(wid, 22, core + 6, 3), body, 0, s * (len / 2 - 11), 0, g);
    });
    [-18, 18].forEach(x => { const f = new THREE.CylinderGeometry(6.5, 6.5, 14, 24); f.rotateX(Math.PI / 2); mesh(f, M.nickel, x, len / 2 - 14, -core / 2 - 7, g); });
    for (let i = 0; i < n; i++) { const f = fan(fs, 25, w); f.rotation.y = Math.PI; f.position.set(0, (i - (n - 1) / 2) * (fs + 2), -core / 2 - 12.5); g.add(f); }
    g.userData.len = len;
    return g;
  }
  function ramStick(ram) {
    const g = new THREE.Group(), w = !!ram.white, h = ram.h, body = tone(M.body, w);
    mesh(box(h - 2, 133, 1.2), M.pcb, -(h - 2) / 2, 0, 0, g);
    mesh(box(4, 120, 1.3), M.gold, -1, 0, 0, g);
    const rgb = ram.model === 'ram', top = rgb ? h - 8 : h - 2;
    [-1, 1].forEach(s => {
      mesh(box(top - 4, 133, 1.6, 0.6), body, -(4 + (top - 4) / 2), 0, s * 1.6, g);
      // 비스듬한 금속 띠
      const strip = mesh(box(0.6, 60, 1.8, 0.3), M.alu, -(top - 6), 20, s * 2.2, g); strip.rotation.z = 0.0;
      mesh(box(3, 128, 0.6, 0.2), M.alu, -(top - 3), 0, s * 2.5, g);
    });
    if (rgb) mesh(box(8, 131, 5, 2), M.glow, -(h - 4), 0, 0, g);       // 위쪽 조명 띠
    return g;
  }

  function build(T, b, only = null) {
    const want = k => !only || only.includes(k);
    const L = layout(b), c = L.c, bd = L.bd;
    const gpu = P.gpu[b.gpu], co = P.cooler[b.cooler], psu = P.psu[b.psu], ram = P.ram[b.ram];
    const root = new THREE.Group(), parts = {};
    const add = (k, o, home = o.position.clone()) => { o.userData.home = home; root.add(o); return (parts[k] = o); };

    // 케이스 (옆 유리는 따로 떼어 panel로)
    if (want('case')) {
    const caseO = T.cc_case.clone(true), panelSrc = [];
    caseO.traverse(m => {
      if (!m.isMesh) return;
      if (m.userData.glass) panelSrc.push(m);
      if (c.white && !m.userData.glass) { m.material = m.material.clone(); m.material.color.set(m.userData.fan ? 0xd9dce0 : /inside/.test(m.name) ? 0xc4c8ce : 0xd5d8dc); m.material.metalness = 0.05; m.material.roughness = 0.55; }
      if (m.userData.fan && co.type === 'aio') { const bb = new THREE.Box3().setFromObject(m); if (bb.min.z > 0) m.visible = false; }   // 앞 팬 자리에 라디에이터
    });
    panelSrc.forEach(m => m.removeFromParent());
    caseO.scale.set(L.SX, L.SY, L.SZ);
    const caseG = new THREE.Group(); caseG.add(caseO); add('case', caseG);
    const panel = new THREE.Group(), pIn = new THREE.Group(); pIn.scale.set(L.SX, L.SY, L.SZ);
    panelSrc.forEach(m => { const g = m.clone(); g.material = LIB.glass; g.castShadow = false; pIn.add(g); });
    panel.add(pIn); add('panel', panel);
    }

    // 메인보드
    if (want('board')) {
    const board = fit(T.cc_board.clone(true), [-2.11, -2.057, 0.098], [V(0, 0, 1), V(0, 1, 0), V(-1, 0, 0)], [94.4, 94.4 * L.ky, 94 * L.kz]);
    board.position.set(L.tray - 6, L.by, L.rear + 3); add('board', board);
    }
    if (want('cpu')) add('cpu', unit(T, 'cpu', [5, 40, 40], V(L.face + 2.5, L.sock.y, L.sock.z)));

    // 램: 4슬롯이면 2·4번, 2슬롯이면 둘 다
    if (want('ram')) {
    const ramG = new THREE.Group();
    (bd.slots === 4 ? [1, 3] : [0, 1]).forEach(i => { const s = ramStick(ram); s.position.set(L.tray - 10, L.ramY, L.ramZ(i)); s.scale.y = Math.min(1, L.ky * 1.05); ramG.add(s); });
    add('ram', ramG);
    }

    // 쿨러
    if (!want('cooler')) { /* 건너뜀 */ } else if (co.type === 'aio') {
      const len = co.rad === 360 ? 400 : 315, z0 = L.rear + c.gpuMaxRad;
      const rad = radiatorPart(co); rad.position.set((L.glass + L.tray) / 2, Math.max(L.top - 12 - len / 2, len / 2 + L.floor), z0 + 40);
      add('rad', rad);
      const pump = pumpBlock(co); pump.position.copy(L.sock);
      add('cooler', pump);
      // 펌프에서 라디에이터 윗단으로 가는 호스 두 줄
      const hoses = new THREE.Group(), top = rad.position.y + len / 2 - 14;
      [-1, 1].forEach(s => hoses.add(tube([
        V(L.face - co.h + 14, L.sock.y + s * 14, L.sock.z + 44),
        V(L.face - co.h + 6, L.sock.y + s * 14 + 16, L.sock.z + 90),
        V(rad.position.x + s * 18, top + 4, z0 + 6),
        V(rad.position.x + s * 18, top - 2, z0 + 19),
      ], 5.5, LIB.tube[co.white ? 'white' : 'black'])));
      hoses.position.copy(pump.position).negate(); pump.add(hoses);
    } else {
      const cool = airCooler(co); cool.position.copy(L.sock); add('cooler', cool);
    }

    // 그래픽카드: 브래킷 쪽 모서리가 슬롯 높이, 뒤판에 닿게
    if (want('gpu')) {
    let card;
    if (gpu.model === 'gpu') card = fit(T.cc_gpu3.clone(true), [-3.5, 0.479, 1.461], [V(0, 0, 1), V(0, -1, 0), V(1, 0, 0)], [gpu.h / 2.942, gpu.thick / 1.068, gpu.len / 7.29]);
    else if (gpu.model === 'gpu2') card = fit(T.cc_gpu2.clone(true), [-94.5, 32.1, 61.1], [V(0, 0, 1), V(1, 0, 0), V(0, 1, 0)], [gpu.h / 72.8, gpu.thick / 64.6, gpu.len / 192.6]);
    else { card = new THREE.Group(); card.add(unit(T, 'gpu_blower', [gpu.h, gpu.thick, gpu.len], V(-gpu.h / 2, -gpu.thick / 2, gpu.len / 2), gpu.white)); }
    if (gpu.white) card.traverse(m => { if (m.isMesh && m.material.color && m.material.color.getHSL({}).l < 0.25 && !/metal|pcb/i.test(m.material.name)) { m.material = m.material.clone(); m.material.color.set(0xe9ebee); } });
    card.position.copy(L.gpuHome); add('gpu', card);
    }

    // 파워: 아래 칸 뒤쪽
    if (want('psu')) add('psu', unit(T, 'psu', [150, 86, psu.len], V((L.glass + L.tray) / 2 + 8, L.floor + 45, L.rear + 4 + psu.len / 2), psu.white));

    return { root, parts, L };
  }

  /* ───────── 스튜디오: 밝은 회색 배경, 바닥 그림자, 실내 반사 ───────── */
  function studio(el, { fov = 28 } = {}) {
    const renderer = new THREE.WebGLRenderer({ antialias: true, preserveDrawingBuffer: true });
    renderer.setPixelRatio(Math.min(devicePixelRatio, 2));
    renderer.toneMapping = THREE.NeutralToneMapping; renderer.toneMappingExposure = 0.95;
    renderer.shadowMap.enabled = true; renderer.shadowMap.type = THREE.PCFSoftShadowMap;
    renderer.domElement.style.cssText = 'position:absolute;inset:0;width:100%;height:100%;display:block';
    el.prepend(renderer.domElement);
    const scene = new THREE.Scene();
    const bg = document.createElement('canvas'); bg.width = 8; bg.height = 256;
    const cx = bg.getContext('2d'), gr = cx.createLinearGradient(0, 0, 0, 256);
    gr.addColorStop(0, '#eef0f3'); gr.addColorStop(0.62, '#dfe2e7'); gr.addColorStop(1, '#d3d7dd');
    cx.fillStyle = gr; cx.fillRect(0, 0, 8, 256);
    scene.background = new THREE.CanvasTexture(bg); scene.background.colorSpace = THREE.SRGBColorSpace;
    scene.environment = new THREE.PMREMGenerator(renderer).fromScene(new RoomEnvironment(), 0.04).texture;
    scene.environmentIntensity = 0.9;
    const key = new THREE.DirectionalLight(0xffffff, 2.4); key.position.set(-900, 1000, 600); key.castShadow = true;
    key.shadow.mapSize.set(2048, 2048); Object.assign(key.shadow.camera, { left: -500, right: 500, top: 500, bottom: -500, near: 100, far: 3000 });
    key.shadow.bias = -0.0005; key.shadow.normalBias = 0.5; scene.add(key);
    const rim = new THREE.DirectionalLight(0xffffff, 0.8); rim.position.set(700, 500, -900); scene.add(rim);
    const inner = new THREE.PointLight(0xffffff, 200000, 900); inner.position.set(-120, 320, 80); scene.add(inner);   // 케이스 안을 밝힌다
    const floor = new THREE.Mesh(new THREE.CircleGeometry(3000, 64), new THREE.ShadowMaterial({ opacity: 0.2 }));
    floor.rotation.x = -Math.PI / 2; floor.position.y = -8; floor.receiveShadow = true; scene.add(floor);
    const camera = new THREE.PerspectiveCamera(fov, 1, 10, 9000);
    const size = () => { const w = el.clientWidth || 1, h = el.clientHeight || 1; renderer.setSize(w, h, false); camera.aspect = w / h; camera.updateProjectionMatrix(); };
    new ResizeObserver(size).observe(el); size();
    return { renderer, scene, camera, inner, size };
  }

  /* ───────── 부품 하나만: 목록 카드 썸네일용 ───────── */
  function ssdStick() {
    const g = new THREE.Group();
    mesh(box(80, 1, 22, 0.4), M.pcb, 0, 0, 0, g);
    mesh(box(58, 1.4, 20, 0.6), M.plastic.black, 6, 1.2, 0, g);          // 위에 붙은 검은 방열 스티커
    mesh(box(6, 0.8, 19, 0.2), M.gold, -37, 0.2, 0, g);
    return g;
  }
  function partOnly(T, cat, id) {
    if (cat === 'ssd') return ssdStick();
    const b = { ...PRESETS.pass, [cat]: id }, g = new THREE.Group();
    const keys = cat === 'case' ? ['case', 'panel'] : cat === 'cooler' ? ['cooler', 'rad'] : [cat];
    const asm = build(T, b, [cat]);
    keys.forEach(k => asm.parts[k] && g.add(asm.parts[k]));
    return g;
  }
  const VIEW = { case: [-1, 0.45, 0.9], board: [-1, 0.18, 0.3], gpu: [-0.9, -0.55, 0.8], cooler: [-1, 0.35, 1], ram: [-0.35, 0.25, 1], psu: [-1, 0.55, 0.9], cpu: [-1, 0.7, 0.5], ssd: [0.3, 1, 0.6] };
  // 같은 조명으로 찍어 PNG 주소를 돌려준다. 하나씩 차례로 찍고, 찍은 것은 기억한다
  function thumbs(T, w = 320, h = 240) {
    const r = new THREE.WebGLRenderer({ antialias: true, alpha: true, preserveDrawingBuffer: true });
    r.setSize(w, h); r.toneMapping = THREE.NeutralToneMapping; r.toneMappingExposure = 0.95;
    const scene = new THREE.Scene();
    scene.environment = new THREE.PMREMGenerator(r).fromScene(new RoomEnvironment(), 0.04).texture;
    const key = new THREE.DirectionalLight(0xffffff, 2.2); key.position.set(-900, 1000, 600); scene.add(key);
    const rim = new THREE.DirectionalLight(0xffffff, 0.9); rim.position.set(700, 400, -900); scene.add(rim);
    const cam = new THREE.PerspectiveCamera(24, w / h, 1, 30000);
    const done = new Map(); let chain = Promise.resolve();
    return (cat, id) => {
      const k = cat + '|' + id;
      if (!done.has(k)) done.set(k, chain = chain.then(() => new Promise(res => requestAnimationFrame(() => {
        const o = partOnly(T, cat, id); scene.add(o);
        const bb = new THREE.Box3().setFromObject(o), c = bb.getCenter(V()), s = bb.getSize(V()).length();
        cam.position.copy(c).addScaledVector(V(...VIEW[cat]).normalize(), s * 1.85); cam.lookAt(c);
        r.render(scene, cam); const url = r.domElement.toDataURL('image/png');
        scene.remove(o); res(url);
      }))));
      return done.get(k);
    };
  }

  return { loadModels, build, layout, studio, thumbs, CREDITS, LIB };
};
