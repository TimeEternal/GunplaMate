import { AbilityConstant, UIAbility, Want } from '@kit.AbilityKit';
import { display, window } from '@kit.ArkUI';
import { BusinessError } from '@kit.BasicServicesKit';
import { AppState } from '../theme/GunplaTheme';
import { BuildProgressStore } from '../services/storage/BuildProgressStore';
import { AppLogger } from '../utils/AppLogger';

const LOG_TAG: string = 'EntryAbility';

export default class EntryAbility extends UIAbility {
  private mainWindow: window.Window | null = null;

  onCreate(_want: Want, _launchParam: AbilityConstant.LaunchParam): void {
    BuildProgressStore.instance.init(this.context);
    AppLogger.info(LOG_TAG, 'EntryAbility onCreate initialized progress store');
  }

  onWindowStageCreate(windowStage: window.WindowStage): void {
    windowStage.getMainWindow().then((win: window.Window) => {
      this.mainWindow = win;
      win.setWindowLayoutFullScreen(true).then(() => {
        this.syncAvoidAreas(win);
        this.syncSystemBarStyle(win);
      }).catch((err: BusinessError) => {
        AppLogger.warn(LOG_TAG, 'setWindowLayoutFullScreen failed: %{public}d', err.code);
      });

      win.on('avoidAreaChange', () => {
        this.syncAvoidAreas(win);
      });
    }).catch((err: BusinessError) => {
      AppLogger.warn(LOG_TAG, 'getMainWindow failed: %{public}d', err.code);
    });

    windowStage.loadContent('pages/Index', (err: BusinessError) => {
      if (err.code) {
        AppLogger.error(LOG_TAG, 'Failed to load content: %{public}d %{public}s', err.code, err.message);
        return;
      }
      AppLogger.info(LOG_TAG, 'Succeeded in loading pages/Index');
    });
  }

  onWindowStageDestroy(): void {
    if (this.mainWindow) {
      try {
        this.mainWindow.off('avoidAreaChange');
      } catch (e) {
        const err: BusinessError = e as BusinessError;
        AppLogger.debug(LOG_TAG, 'off avoidAreaChange error: %{public}d', err.code);
      }
      this.mainWindow = null;
    }
  }

  private syncAvoidAreas(win: window.Window): void {
    try {
      const sysArea: window.AvoidArea = win.getWindowAvoidArea(window.AvoidAreaType.TYPE_SYSTEM);
      const navArea: window.AvoidArea = win.getWindowAvoidArea(window.AvoidAreaType.TYPE_NAVIGATION_INDICATOR);
      const density: number = this.getDensityPixels();
      const topVp: number = density > 0 ? sysArea.topRect.height / density : 36;
      const bottomVp: number = density > 0 ? navArea.bottomRect.height / density : 16;
      AppState.instance.updateSafeArea(topVp, bottomVp);
    } catch (e) {
      const err: BusinessError = e as BusinessError;
      AppLogger.debug(LOG_TAG, 'syncAvoidAreas failed: %{public}d', err.code);
    }
  }

  private syncSystemBarStyle(win: window.Window): void {
    const isDark: boolean = AppState.instance.isDarkMode;
    const props: window.SystemBarProperties = {
      statusBarContentColor: isDark ? '#F1F5F9' : '#181A1F',
      navigationBarContentColor: isDark ? '#F1F5F9' : '#181A1F'
    };
    win.setWindowSystemBarProperties(props).catch((err: BusinessError) => {
      AppLogger.debug(LOG_TAG, 'setWindowSystemBarProperties failed: %{public}d', err.code);
    });
  }

  private getDensityPixels(): number {
    try {
      const defDisplay: display.Display = display.getDefaultDisplaySync();
      return defDisplay.densityPixels > 0 ? defDisplay.densityPixels : 3;
    } catch (e) {
      return 3;
    }
  }
}
