import { getCurrentWindow } from "@tauri-apps/api/window";

export async function isAppFullscreen(): Promise<boolean> {
  try {
    return await getCurrentWindow().isFullscreen();
  } catch {
    return false;
  }
}

export async function setAppFullscreen(fullscreen: boolean): Promise<boolean> {
  try {
    await getCurrentWindow().setFullscreen(fullscreen);
    return true;
  } catch {
    return false;
  }
}

export async function toggleAppFullscreen(): Promise<void> {
  const fullscreen = await isAppFullscreen();
  await setAppFullscreen(!fullscreen);
}

export async function onWindowResized(handler: () => void): Promise<(() => void) | null> {
  try {
    const unlisten = await getCurrentWindow().onResized(handler);
    return unlisten;
  } catch {
    return null;
  }
}
