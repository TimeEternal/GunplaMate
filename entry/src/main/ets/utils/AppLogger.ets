import { hilog } from '@kit.PerformanceAnalysisKit';

const LOG_DOMAIN: number = 0x0001;

export class AppLogger {
  static debug(tag: string, format: string, ...args: Object[]): void {
    hilog.debug(LOG_DOMAIN, tag, format, ...args);
  }

  static info(tag: string, format: string, ...args: Object[]): void {
    hilog.info(LOG_DOMAIN, tag, format, ...args);
  }

  static warn(tag: string, format: string, ...args: Object[]): void {
    hilog.warn(LOG_DOMAIN, tag, format, ...args);
  }

  static error(tag: string, format: string, ...args: Object[]): void {
    hilog.error(LOG_DOMAIN, tag, format, ...args);
  }
}
