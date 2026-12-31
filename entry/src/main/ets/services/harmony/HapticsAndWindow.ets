import { vibrator } from '@kit.SensorServiceKit';
import { window } from '@kit.ArkUI';
import { common } from '@kit.AbilityKit';
import { BusinessError } from '@kit.BasicServicesKit';
import { AppState } from '../../theme/GunplaTheme';
import { AppLogger } from '../../utils/AppLogger';

const LOG_TAG: string = 'GunplaMateSys';

export class HapticHelper {
  static lightTap(): void {
    HapticHelper.triggerPreset('haptic.effect.soft', 18);
  }

  static softTick(): void {
    HapticHelper.triggerPreset('haptic.clock.timer', 28);
  }

  static successPulse(): void {
    HapticHelper.triggerPreset('haptic.notice.success', 45);
  }

  private static triggerPreset(effectId: string, fallbackDurationMs: number): void {
    if (!AppState.instance.hapticsEnabled) {
      return;
    }
    try {
      vibrator.isSupportEffect(effectId).then((supported: boolean) => {
        if (supported) {
          HapticHelper.startPreset(effectId);
        } else {
          HapticHelper.startFallbackTime(fallbackDurationMs);
        }
      }).catch((err: BusinessError) => {
        AppLogger.debug(LOG_TAG, 'isSupportEffect failed: %{public}d', err.code);
        HapticHelper.startFallbackTime(fallbackDurationMs);
      });
    } catch (e) {
      const err: BusinessError = e as BusinessError;
      AppLogger.debug(LOG_TAG, 'triggerPreset exception: %{public}d', err.code);
    }
  }

  private static startPreset(effectId: string): void {
    try {
      vibrator.startVibration(
        {
          type: 'preset',
          effectId: effectId,
          count: 1
        },
        {
          usage: 'touch'
        },
        (error: BusinessError) => {
          if (error) {
            AppLogger.debug(LOG_TAG, 'startPreset error: %{public}d', error.code);
          }
        }
      );
    } catch (e) {
      const err: BusinessError = e as BusinessError;
      AppLogger.debug(LOG_TAG, 'startPreset exception: %{public}d', err.code);
    }
  }

  private static startFallbackTime(durationMs: number): void {
    try {
      vibrator.startVibration(
        {
          type: 'time',
          duration: durationMs
        },
        {
          usage: 'touch'
        },
        (error: BusinessError) => {
          if (error) {
            AppLogger.debug(LOG_TAG, 'startFallbackTime error: %{public}d', error.code);
          }
        }
      );
    } catch (e) {
      const err: BusinessError = e as BusinessError;
      AppLogger.debug(LOG_TAG, 'startFallbackTime exception: %{public}d', err.code);
    }
  }
}

export class WindowHelper {
  static setKeepScreenOn(context: common.UIAbilityContext | undefined, enabled: boolean): void {
    if (!context) {
      return;
    }
    try {
      window.getLastWindow(context).then((win: window.Window) => {
        win.setWindowKeepScreenOn(enabled).catch((err: BusinessError) => {
          AppLogger.warn(LOG_TAG, 'setWindowKeepScreenOn failed: %{public}d', err.code);
        });
      }).catch((err: BusinessError) => {
        AppLogger.warn(LOG_TAG, 'getLastWindow failed: %{public}d', err.code);
      });
    } catch (e) {
      const err: BusinessError = e as BusinessError;
      AppLogger.warn(LOG_TAG, 'WindowHelper exception: %{public}d', err.code);
    }
  }

  static setStatusBarContentColor(context: common.UIAbilityContext | undefined, isDarkMode: boolean): void {
    if (!context) {
      return;
    }
    try {
      window.getLastWindow(context).then((win: window.Window) => {
        const props: window.SystemBarProperties = {
          statusBarContentColor: isDarkMode ? '#F1F5F9' : '#181A1F',
          navigationBarContentColor: isDarkMode ? '#F1F5F9' : '#181A1F'
        };
        win.setWindowSystemBarProperties(props).catch((err: BusinessError) => {
          AppLogger.debug(LOG_TAG, 'setWindowSystemBarProperties failed: %{public}d', err.code);
        });
      }).catch((err: BusinessError) => {
        AppLogger.debug(LOG_TAG, 'getLastWindow statusBar failed: %{public}d', err.code);
      });
    } catch (e) {
      const err: BusinessError = e as BusinessError;
      AppLogger.debug(LOG_TAG, 'setStatusBarContentColor exception: %{public}d', err.code);
    }
  }
}
