import { VerticalLayout } from '../../core/api/models';

/** A part of the picture, in fractions of its width and height. */
export interface Box {
  x: number;
  y: number;
  width: number;
  height: number;
}

/** Shape of the camera area (1080 × 640) and of the game area, same as VerticalRenderer on the backend. */
const CAMERA = 27 / 16;
const GAME = { CROP: 9 / 16, FACECAM: 27 / 32 } as const;
/** Share of the height of the vertical video taken by the camera. */
export const CAMERA_HEIGHT = 640 / 1920;

/** The biggest part of the picture with the shape of the game area. */
export function gameBox(layout: VerticalLayout, aspect: number): Box {
  const shape = GAME[layout.mode];
  const width = Math.min(1, shape / aspect);
  const height = Math.min(1, aspect / shape);
  return { x: (1 - width) * layout.cropX, y: (1 - height) / 2, width, height };
}

export function cameraBox(layout: VerticalLayout, aspect: number): Box {
  const width = Math.min(layout.camWidth, CAMERA / aspect);
  const height = (width * aspect) / CAMERA;
  return { x: Math.min(layout.camX, 1 - width), y: Math.min(layout.camY, 1 - height), width, height };
}

const clamp = (value: number, max = 1) => Math.min(max, Math.max(0, value));

/** The layout once a box was moved by dx, dy (fractions of the picture). */
export function moved(layout: VerticalLayout, what: 'game' | 'camera', dx: number, dy: number, aspect: number): VerticalLayout {
  if (what === 'camera') {
    const box = cameraBox(layout, aspect);
    return { ...layout, camX: clamp(box.x + dx, 1 - box.width), camY: clamp(box.y + dy, 1 - box.height) };
  }
  const free = 1 - gameBox(layout, aspect).width;
  return free > 0 ? { ...layout, cropX: clamp(layout.cropX + dx / free) } : layout;
}
