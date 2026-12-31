export interface ThemeColors {
  bg: string;
  card: string;
  elevated: string;
  surfaceSubtle: string;
  textPrimary: string;
  textSecondary: string;
  textMuted: string;
  border: string;
  navy: string;
  accent: string;
  accentHighlight: string;
  accentSoft: string;
  amber: string;
  amberStroke: string;
  amberSoft: string;
  emerald: string;
  emeraldText: string;
  emeraldSoft: string;
  steel: string;
  steelSoft: string;
  runnerChipBg: string;
  dockBg: string;
  overlayMask: string;
  skeleton: string;
  shadowColor: string;
}

export class Spacing {
  static readonly xs: number = 4;
  static readonly sm: number = 8;
  static readonly md: number = 12;
  static readonly lg: number = 16;
  static readonly xl: number = 20;
  static readonly xxl: number = 24;
  static readonly touchMin: number = 44;
  static readonly dockButtonH: number = 48;
}

export class Radius {
  static readonly sm: number = 8;
  static readonly md: number = 12;
  static readonly lg: number = 16;
  static readonly xl: number = 20;
  static readonly pill: number = 999;
}

export class TypeScale {
  static readonly hero: number = 24;
  static readonly title: number = 20;
  static readonly section: number = 16;
  static readonly partCode: number = 17;
  static readonly body: number = 15;
  static readonly label: number = 13;
  static readonly caption: number = 12;
}

export class MotionTokens {
  static readonly fast: number = 140;
  static readonly normal: number = 220;
  static readonly focusZoom: number = 280;
}

// Precision Swiss Workbench (Light) — WCAG >= 4.5:1 verified
const LIGHT_COLORS: ThemeColors = {
  bg: '#F8FAFC',
  card: '#FFFFFF',
  elevated: '#FFFFFF',
  surfaceSubtle: '#F1F3F5',
  textPrimary: '#0F172A',
  textSecondary: '#475569',
  textMuted: '#64748B',
  border: '#E4E7EB',
  navy: '#1E3A5F',
  accent: '#DC2626',
  accentHighlight: '#DC2626',
  accentSoft: '#FEF2F2',
  amber: '#B45309',
  amberStroke: '#F59E0B',
  amberSoft: '#FEF3C7',
  emerald: '#047857',
  emeraldText: '#047857',
  emeraldSoft: '#ECFDF5',
  steel: '#1D4ED8',
  steelSoft: '#EFF6FF',
  runnerChipBg: '#F1F5F9',
  dockBg: '#FFFFFF',
  overlayMask: 'rgba(9, 13, 18, 0.58)',
  skeleton: '#E2E8F0',
  shadowColor: 'rgba(15, 23, 42, 0.08)'
};

// OLED Cutting-Mat Night Mode (Dark) — low glare, crisp contrast
const DARK_COLORS: ThemeColors = {
  bg: '#090D12',
  card: '#121821',
  elevated: '#1A2230',
  surfaceSubtle: '#161E29',
  textPrimary: '#F8FAFC',
  textSecondary: '#94A3B8',
  textMuted: '#64748B',
  border: '#263244',
  navy: '#1E3A5F',
  accent: '#DC2626',
  accentHighlight: '#EF4444',
  accentSoft: '#35181B',
  amber: '#FCD34D',
  amberStroke: '#F59E0B',
  amberSoft: '#2E220D',
  emerald: '#10B981',
  emeraldText: '#34D399',
  emeraldSoft: '#0F2922',
  steel: '#60A5FA',
  steelSoft: '#16253E',
  runnerChipBg: '#1C2635',
  dockBg: '#0E141C',
  overlayMask: 'rgba(0, 0, 0, 0.78)',
  skeleton: '#1E293B',
  shadowColor: 'rgba(0, 0, 0, 0.42)'
};

@ObservedV2
export class AppState {
  static readonly instance: AppState = new AppState();

  @Trace isDarkMode: boolean = false;
  @Trace isLeftHanded: boolean = false;
  @Trace autoKeepScreenOn: boolean = true;
  @Trace hapticsEnabled: boolean = true;
  @Trace safeTopVp: number = 36;
  @Trace safeBottomVp: number = 16;

  private constructor() {}

  palette(): ThemeColors {
    return this.isDarkMode ? DARK_COLORS : LIGHT_COLORS;
  }

  bg(): string {
    return this.palette().bg;
  }

  card(): string {
    return this.palette().card;
  }

  elevated(): string {
    return this.palette().elevated;
  }

  surfaceSubtle(): string {
    return this.palette().surfaceSubtle;
  }

  textPrimary(): string {
    return this.palette().textPrimary;
  }

  textSecondary(): string {
    return this.palette().textSecondary;
  }

  textMuted(): string {
    return this.palette().textMuted;
  }

  border(): string {
    return this.palette().border;
  }

  navy(): string {
    return this.palette().navy;
  }

  accent(): string {
    return this.palette().accent;
  }

  accentHighlight(): string {
    return this.palette().accentHighlight;
  }

  accentSoft(): string {
    return this.palette().accentSoft;
  }

  amber(): string {
    return this.palette().amber;
  }

  amberStroke(): string {
    return this.palette().amberStroke;
  }

  amberSoft(): string {
    return this.palette().amberSoft;
  }

  emerald(): string {
    return this.palette().emerald;
  }

  emeraldText(): string {
    return this.palette().emeraldText;
  }

  emeraldSoft(): string {
    return this.palette().emeraldSoft;
  }

  steel(): string {
    return this.palette().steel;
  }

  steelSoft(): string {
    return this.palette().steelSoft;
  }

  runnerChipBg(): string {
    return this.palette().runnerChipBg;
  }

  dockBg(): string {
    return this.palette().dockBg;
  }

  overlayMask(): string {
    return this.palette().overlayMask;
  }

  skeleton(): string {
    return this.palette().skeleton;
  }

  cardShadow(): ShadowOptions {
    return {
      radius: this.isDarkMode ? 12 : 14,
      color: this.palette().shadowColor,
      offsetX: 0,
      offsetY: this.isDarkMode ? 4 : 3
    };
  }

  updateSafeArea(topVp: number, bottomVp: number): void {
    this.safeTopVp = topVp > 0 ? topVp : 0;
    this.safeBottomVp = bottomVp > 0 ? bottomVp : 0;
  }
}
