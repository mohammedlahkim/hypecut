import { Injectable } from '@angular/core';

import { RecordedMoment, RollingRecorder } from './rolling-recorder';

/** A recording in progress. */
export interface Recording {
  /** False when the user did not share the sound of the tab: the clips will be silent. */
  readonly hasSound: boolean;
  /** True when only the player of this page is filmed (the user shared this very tab). */
  readonly playerOnly: boolean;
  save(at: number, before?: number, after?: number): Promise<RecordedMoment | null>;
  stop(): void;
}

/** Chrome's way to film one element of the page instead of the whole tab. Not in TypeScript's types yet. */
interface ElementTarget {
  fromElement(element: Element): Promise<unknown>;
}
type CroppableTrack = MediaStreamTrack & {
  restrictTo?: (target: unknown) => Promise<void>;
  cropTo?: (target: unknown) => Promise<void>;
};

/**
 * Films a browser tab with the browser's own screen sharing: the user chooses the tab and can stop at any time.
 * Nothing leaves the computer except the moments asked for with {@link Recording.save}.
 */
@Injectable({ providedIn: 'root' })
export class ClipRecorder {
  /** Phones cannot share a tab; Safari cannot record WebM. */
  readonly supported =
    typeof MediaRecorder !== 'undefined' &&
    typeof navigator.mediaDevices?.getDisplayMedia === 'function' &&
    MediaRecorder.isTypeSupported('video/webm');

  /**
   * Must be called from a click. Rejects with a NotAllowedError when the user closes the browser's question.
   *
   * @param player filmed alone when the user shares this tab
   * @param onEnd the user stopped sharing from the browser's own bar
   */
  async start(player: Element | null, onEnd: () => void): Promise<Recording> {
    const stream = await navigator.mediaDevices.getDisplayMedia({
      video: { frameRate: { ideal: 30, max: 30 } },
      audio: { echoCancellation: false, noiseSuppression: false, autoGainControl: false },
      preferCurrentTab: true, // Chrome and Edge: offers this tab first
      selfBrowserSurface: 'include',
    } as DisplayMediaStreamOptions);

    const [video] = stream.getVideoTracks();
    const playerOnly = player ? await filmOnly(video, player) : false;
    const recorder = new RollingRecorder(stream);
    const stop = () => {
      recorder.stop();
      stream.getTracks().forEach((track) => track.stop());
    };
    video.addEventListener('ended', () => {
      stop();
      onEnd();
    });
    return { hasSound: stream.getAudioTracks().length > 0, playerOnly, save: (at, before, after) => recorder.save(at, before, after), stop };
  }
}

/** False when the shared tab is another one (nothing to cut out), or when the browser cannot do it. */
async function filmOnly(track: CroppableTrack, element: Element): Promise<boolean> {
  const { RestrictionTarget, CropTarget } = window as unknown as { RestrictionTarget?: ElementTarget; CropTarget?: ElementTarget };
  try {
    if (RestrictionTarget && track.restrictTo) {
      await track.restrictTo(await RestrictionTarget.fromElement(element)); // the element alone, even under a message
      return true;
    }
    if (CropTarget && track.cropTo) {
      await track.cropTo(await CropTarget.fromElement(element)); // that area of the tab
      return true;
    }
  } catch {
    // another tab, a window or a screen was shared: film it whole
  }
  return false;
}
