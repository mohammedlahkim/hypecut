// Films index.html into the homepage video. Needs Node 22+, Edge or Chrome, and FFmpeg.
//   node scripts/explainer/render.mjs                     the video and its poster, in frontend/public/video
//   node scripts/explainer/render.mjs --sound             only the sound again, on the same pictures
//   node scripts/explainer/render.mjs --stills 3,8.5 DIR  only these instants, as pictures
//   node scripts/explainer/render.mjs --serve             watch it in a browser
import { spawn, spawnSync } from 'node:child_process';
import { createServer } from 'node:http';
import { copyFileSync, existsSync, mkdirSync, mkdtempSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { extname, join, normalize, resolve } from 'node:path';

import { makeEffects } from './sound.mjs';

const ROOT = resolve(import.meta.dirname, '../..');
const VIDEO = join(ROOT, 'frontend/public/video/explainer.mp4');
const EFFECTS = 0.6;
const FPS = 30;
const WORKERS = 6;
const TYPES = { '.html': 'text/html', '.webp': 'image/webp', '.woff2': 'font/woff2' };
const BROWSER = [
  process.env.BROWSER_PATH,
  'C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe',
  'C:/Program Files/Google/Chrome/Application/chrome.exe',
  '/usr/bin/google-chrome',
].find((path) => path && existsSync(path));

const server = createServer((request, response) => {
  const path = normalize(join(ROOT, decodeURIComponent(request.url.split('?')[0])));
  // only this folder, the art and the fonts: never .env
  if (!TYPES[extname(path)] || !path.startsWith(ROOT) || !existsSync(path)) return response.writeHead(404).end();
  response.writeHead(200, { 'Content-Type': TYPES[extname(path)] }).end(readFileSync(path));
});
await new Promise((done) => server.listen(process.argv.includes('--serve') ? 4300 : 0, '127.0.0.1', done));
const url = `http://127.0.0.1:${server.address().port}/scripts/explainer/index.html`;
if (process.argv.includes('--serve')) {
  console.log(`${url}#play`);
} else {
  const temp = mkdtempSync(join(tmpdir(), 'explainer-'));
  try {
    await film(temp);
  } finally {
    server.close();
    try {
      rmSync(temp, { recursive: true, force: true, maxRetries: 5, retryDelay: 300 });
    } catch {
      console.log(`Left behind: ${temp}`);
    }
  }
}

async function film(temp) {
  const stills = process.argv.indexOf('--stills');
  if (stills > 0) {
    const page = await open(join(temp, 'browser'));
    for (const t of process.argv[stills + 1].split(',')) await shoot(page, +t, join(process.argv[stills + 2], `${t.padStart(6, '0')}.jpg`));
    return page.close();
  }
  if (process.argv.includes('--sound')) {
    const page = await open(join(temp, 'browser'));
    const sound = await soundOf(page);
    await page.close();
    copyFileSync(VIDEO, join(temp, 'before.mp4'));
    return addSound(sound, join(temp, 'before.mp4'), temp);
  }
  const pages = await Promise.all(Array.from({ length: WORKERS }, (_, i) => open(join(temp, `browser${i}`))));
  const frames = Math.round((await pages[0].run('DURATION')) * FPS);
  const sound = await soundOf(pages[0]);
  console.log('chapters', await pages[0].run('JSON.stringify(CHAPTERS)'), 'frames', frames);
  let next = 0;
  await Promise.all(pages.map(async (page) => {
    while (next < frames) {
      const i = next++;
      await shoot(page, i / FPS, join(temp, `${String(i).padStart(5, '0')}.jpg`));
    }
    await page.close();
  }));
  const out = join(ROOT, 'frontend/public/video');
  mkdirSync(out, { recursive: true });
  ffmpeg('-framerate', String(FPS), '-i', join(temp, '%05d.jpg'), '-c:v', 'libx264', '-preset', 'slow', '-crf', '23',
    '-pix_fmt', 'yuv420p', '-vf', 'scale=out_color_matrix=bt709:out_range=tv', '-colorspace', 'bt709', '-color_primaries', 'bt709', '-color_trc', 'bt709',
    '-movflags', '+faststart', join(temp, 'silent.mp4'));
  addSound(sound, join(temp, 'silent.mp4'), temp);
  ffmpeg('-i', join(temp, `${String(7 * FPS).padStart(5, '0')}.jpg`), '-vf', 'scale=1280:-1', '-quality', '82', join(out, 'explainer-poster.webp'));
}

async function soundOf(page) {
  return JSON.parse(await page.run('JSON.stringify({ voice: VOICE, effects: EFFECTS, duration: DURATION })'));
}

/** Voice, music and effects on the pictures of `video`, which are copied as they are. */
function addSound({ voice, effects, duration }, video, temp) {
  writeFileSync(join(temp, 'effects.wav'), makeEffects(effects, duration));
  const lines = voice.map((v, i) => `[${i + 3}:a]atrim=${v.from}:${v.to},asetpts=PTS-STARTPTS,aresample=48000,aformat=channel_layouts=stereo,adelay=${Math.round(v.at * 1000)}:all=1[v${i}]`);
  const mix = [...lines,
    `${voice.map((_, i) => `[v${i}]`).join('')}amix=inputs=${voice.length}:normalize=0,volume=7dB,apad=whole_dur=${duration},asplit[voice][key]`,
    // the song as it is, from its first second; it only goes down a little while someone speaks
    '[1:a]aresample=48000,aformat=channel_layouts=stereo,volume=-7dB[loud]',
    '[loud][key]sidechaincompress=threshold=0.05:ratio=1.5:attack=150:release=1200[music]',
    `[2:a]volume=${EFFECTS}[effects]`,
    '[voice][music][effects]amix=inputs=3:normalize=0,alimiter=limit=0.84:level=0[a]'].join(';');
  ffmpeg('-i', video, '-i', join(import.meta.dirname, 'music.mp3'), '-i', join(temp, 'effects.wav'), ...voice.flatMap((v) => ['-i', join(import.meta.dirname, 'voice', v.file)]),
    '-filter_complex', mix, '-map', '0:v', '-map', '[a]', '-t', String(duration), '-c:v', 'copy', '-c:a', 'aac', '-b:a', '160k', '-movflags', '+faststart', VIDEO);
}

function ffmpeg(...args) {
  const done = spawnSync(process.env.FFMPEG_PATH ?? 'ffmpeg', ['-hide_banner', '-loglevel', 'error', '-y', ...args], { stdio: 'inherit' });
  if (done.status !== 0) throw new Error('FFmpeg failed');
}

async function shoot(page, seconds, file) {
  await page.run(`seek(${seconds})`);
  const { data } = await page.send('Page.captureScreenshot', { format: 'jpeg', quality: 95 });
  writeFileSync(file, Buffer.from(data, 'base64'));
}

/** A browser without a window, driven through its debugging port. */
async function open(profile) {
  const browser = spawn(BROWSER, ['--headless=new', '--remote-debugging-port=0', `--user-data-dir=${profile}`, '--no-first-run', '--hide-scrollbars', 'about:blank']);
  const port = await new Promise((done, fail) => {
    browser.stderr.on('data', (text) => { const found = /ws:\/\/[^:]+:(\d+)/.exec(text); if (found) done(found[1]); });
    browser.on('exit', () => fail(new Error('The browser did not start')));
  });
  const tab = (await (await fetch(`http://127.0.0.1:${port}/json`)).json()).find((target) => target.type === 'page');
  const socket = new WebSocket(tab.webSocketDebuggerUrl);
  await new Promise((done) => socket.addEventListener('open', done));
  const waiting = new Map();
  let id = 0;
  socket.addEventListener('message', ({ data }) => {
    const answer = JSON.parse(data);
    const w = waiting.get(answer.id);
    waiting.delete(answer.id);
    if (answer.error) w?.fail(new Error(answer.error.message));
    else w?.done(answer.result);
  });
  const send = (method, params = {}) => new Promise((done, fail) => {
    waiting.set(++id, { done, fail });
    socket.send(JSON.stringify({ id, method, params }));
  });
  const run = async (expression) => {
    const { result, exceptionDetails } = await send('Runtime.evaluate', { expression, awaitPromise: true, returnByValue: true });
    if (exceptionDetails) throw new Error(exceptionDetails.exception?.description ?? exceptionDetails.text);
    return result.value;
  };
  await send('Emulation.setDeviceMetricsOverride', { width: 1920, height: 1080, deviceScaleFactor: 1, mobile: false });
  await send('Page.navigate', { url });
  for (let i = 0; i < 100 && !(await run('!!window.ready').catch(() => false)); i++) await new Promise((r) => setTimeout(r, 100));
  await run('ready');
  // waits for the end: Windows keeps the files of a running program
  const ended = new Promise((done) => browser.on('exit', done));
  return { send, run, close: () => { send('Browser.close').catch(() => {}); return ended; } };
}
