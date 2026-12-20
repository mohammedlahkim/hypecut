import { describe, expect, it } from 'vitest';

import { VerticalLayout } from '../../core/api/models';
import { cameraBox, gameBox, moved } from './vertical-geometry';

const WIDE = 16 / 9;
const layout = (change: Partial<VerticalLayout> = {}): VerticalLayout => ({ mode: 'CROP', cropX: 0.5, camX: 0, camY: 0, camWidth: 0.25, ...change });

describe('vertical geometry', () => {
  it('keeps the whole height of a wide picture, and the whole width of a narrow one', () => {
    const wide = gameBox(layout(), WIDE);
    expect(wide.height).toBe(1);
    expect(wide.width * WIDE).toBeCloseTo(9 / 16);
    expect(wide.x).toBeCloseTo((1 - wide.width) / 2);
    expect(gameBox(layout(), 0.4)).toMatchObject({ x: 0, width: 1 });
  });

  it('keeps the camera in its shape and inside the picture', () => {
    const box = cameraBox(layout({ camX: 1, camY: 1, camWidth: 0.3 }), WIDE);
    expect((box.width * WIDE) / box.height).toBeCloseTo(27 / 16);
    expect(box.x + box.width).toBeCloseTo(1);
    expect(box.y + box.height).toBeCloseTo(1);
  });

  it('moves with the pointer and stops at the edges', () => {
    const free = 1 - gameBox(layout(), WIDE).width;
    expect(moved(layout(), 'game', free / 4, 0, WIDE).cropX).toBeCloseTo(0.75);
    expect(moved(layout(), 'game', 9, 0, WIDE).cropX).toBe(1);
    expect(moved(layout(), 'game', 1, 0, 0.4).cropX).toBe(0.5); // nothing to choose
    const camera = moved(layout({ camX: 0.1, camY: 0.1 }), 'camera', 0.2, -1, WIDE);
    expect(camera.camX).toBeCloseTo(0.3);
    expect(camera.camY).toBe(0);
    expect(moved(layout(), 'camera', 5, 0, WIDE).camX).toBeCloseTo(0.75);
  });
});
