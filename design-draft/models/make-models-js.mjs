// glb를 바꾼 뒤 `node models/make-models-js.mjs`로 models.js를 다시 만든다.
// models.js는 glb를 base64로 담아, index.html을 더블클릭(file://)으로 열어도 3D가 뜨게 한다.
import { readFileSync, writeFileSync, readdirSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const dir = dirname(fileURLToPath(import.meta.url));
const names = readdirSync(dir).filter(f => f.endsWith('.glb')).map(f => f.slice(0, -4)).sort();
const body = names.map(n => `  ${n}: "${readFileSync(join(dir, n + '.glb')).toString('base64')}"`).join(',\n');
writeFileSync(join(dir, 'models.js'), `// make-models-js.mjs가 만든 파일. 직접 고치지 마세요.\nwindow.MODEL_DATA = {\n${body}\n};\n`);
console.log(`models.js: ${names.length}개 모델 (${names.join(', ')})`);
