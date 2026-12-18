// Guards for global CSS (jsdom does not apply it). Reads the source files through Node's fs.
type Fs = { readFileSync(path: string, enc: string): string };
let fs: Fs;
const cwd = (globalThis as unknown as { process: { cwd(): string } }).process.cwd();
const read = (name: string) => fs.readFileSync(`${cwd}/src/styles/${name}`, 'utf-8').replace(/\r\n/g, '\n');

beforeAll(async () => {
  const mod = 'node:' + 'fs';
  fs = (await import(/* @vite-ignore */ mod)) as Fs;
});

/** The base `button, .btn { ... }` rule, up to its first closing brace at column 0. */
function baseButtonRule(): string {
  const css = read('_buttons.scss');
  const start = css.indexOf('button,\n.btn {');
  return css.slice(start, css.indexOf('\n}\n', start));
}

describe('global styles', () => {
  it('leaves ::after free on buttons for the [data-tip] tooltips', () => {
    expect(read('_buttons.scss')).not.toContain('::after');
  });

  it('does not clip button overflow, so tooltips can show outside the button', () => {
    expect(baseButtonRule()).not.toMatch(/overflow:\s*hidden/);
  });

  it('does not blur behind every card (they sit over a live canvas)', () => {
    const css = read('_surfaces.scss');
    const card = css.slice(css.indexOf('.card,\n.panel {'), css.indexOf('}', css.indexOf('.card,\n.panel {')));
    expect(card).not.toContain('backdrop-filter');
  });
});
