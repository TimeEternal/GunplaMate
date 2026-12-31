export function formatDurationCompact(totalSeconds: number): string {
  const safeSec: number = totalSeconds > 0 ? Math.floor(totalSeconds) : 0;
  const hours: number = Math.floor(safeSec / 3600);
  const mins: number = Math.floor((safeSec % 3600) / 60);
  const secs: number = safeSec % 60;
  const mm: string = mins < 10 ? `0${mins}` : `${mins}`;
  const ss: string = secs < 10 ? `0${secs}` : `${secs}`;
  if (hours > 0) {
    return `${hours}:${mm}:${ss}`;
  }
  return `${mm}:${ss}`;
}

export function formatCutProgressText(
  cutCount: number,
  totalParts: number,
  currentStepIdx: number,
  totalSteps: number,
  currentPageIdx: number,
  totalPages: number
): string {
  if (totalParts === 0) {
    return `说明书浏览 · 第 ${currentPageIdx + 1}/${Math.max(1, totalPages)} 页`;
  }
  if (totalSteps > 0) {
    return `已剪 ${cutCount}/${totalParts} 件 · 第 ${currentStepIdx + 1}/${totalSteps} 步`;
  }
  return `已剪 ${cutCount}/${totalParts} 件 · 第 ${currentPageIdx + 1}/${Math.max(1, totalPages)} 页`;
}
