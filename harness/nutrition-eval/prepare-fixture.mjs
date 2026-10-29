// Explicit public-fixture re-preparation only; never called by evaluation or grading.
import fs from 'node:fs/promises';
import path from 'node:path';
import crypto from 'node:crypto';
import { fileURLToPath } from 'node:url';
const moduleRoot = path.dirname(fileURLToPath(import.meta.url));
const repository = path.resolve(moduleRoot, '../..');
const id = process.argv[2];
const sha = data => crypto.createHash('sha256').update(data).digest('hex');
export function stripMetadata(bytes) {
  if (bytes[0] !== 255 || bytes[1] !== 216) throw Error('INVALID_JPEG');
  const segments = [bytes.subarray(0, 2)];
  let position = 2;
  while (position < bytes.length) {
    if (bytes[position] !== 255) throw Error('INVALID_MARKER');
    const start = position;
    while (bytes[position] === 255) position++;
    const marker = bytes[position++];
    if (marker === 218 || marker === 217) {
      segments.push(bytes.subarray(start));
      return Buffer.concat(segments);
    }
    const length = bytes.readUInt16BE(position);
    if (length < 2 || position + length > bytes.length) throw Error('INVALID_SEGMENT');
    if (!(marker >= 225 && marker <= 239) && marker !== 254) segments.push(bytes.subarray(start, position + length));
    position += length;
  }
  throw Error('TRUNCATED_JPEG');
}
try {
  if (!/^[a-z0-9][a-z0-9-]{0,63}$/.test(id ?? '') || process.argv.length !== 3) throw Error('ARGUMENTS');
  const provenance = JSON.parse(await fs.readFile(path.join(repository, 'harness/eval-data', id, 'provenance.json'), 'utf8'));
  const url = new URL(provenance.downloadUrl);
  if (url.protocol !== 'https:' || !['upload.wikimedia.org', 'thumb.wikimedia.org'].includes(url.hostname) || url.username || url.password || url.search || url.hash) throw Error('SOURCE_URL');
  const response = await fetch(url, { redirect: 'error', signal: AbortSignal.timeout(25000), headers: { 'User-Agent': 'FoodUs-controlled-public-fixtures/1.0' } });
  if (!response.ok) throw Error('HTTP_' + response.status);
  const reader = response.body.getReader();
  const chunks = []; let count = 0;
  try {
    while (true) {
      const { done, value } = await reader.read();
      if (done) break;
      count += value.length;
      if (count > 2000000) throw Error('SOURCE_TOO_LARGE');
      chunks.push(value);
    }
  } finally { await reader.cancel(); }
  const original = Buffer.concat(chunks);
  const image = stripMetadata(original);
  if (sha(original) !== provenance.sourceSha256 || sha(image) !== provenance.imageSha256 || image.length > 1000000) throw Error('SOURCE_OR_DERIVED_HASH_MISMATCH');
  const runs = path.join(moduleRoot, 'runs');
  await fs.mkdir(runs, { recursive: true });
  if ((await fs.lstat(runs)).isSymbolicLink()) throw Error('UNSAFE_OUTPUT');
  const directory = path.join(runs, 'preparation-' + crypto.randomUUID());
  await fs.mkdir(directory);
  await fs.writeFile(path.join(directory, id + '.jpg'), image, { flag: 'wx' });
  await fs.writeFile(path.join(directory, 'report.json'), JSON.stringify({ status: 'PASS', caseId: id, imageSha256: sha(image), provenanceSource: provenance.sourcePage, output: id + '.jpg' }, null, 2), { flag: 'wx' });
  console.log('PASS nutrition-fixture image=' + path.join(directory, id + '.jpg'));
} catch {
  console.log('FAIL nutrition-fixture reason=PREPARATION_FAILED_NO_CORPUS_CHANGED');
  process.exitCode = 1;
}
