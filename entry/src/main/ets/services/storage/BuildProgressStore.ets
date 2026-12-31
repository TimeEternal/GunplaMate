import { preferences } from '@kit.ArkData';
import { common } from '@kit.AbilityKit';
import { BusinessError } from '@kit.BasicServicesKit';
import { AppState } from '../../theme/GunplaTheme';
import { AppLogger } from '../../utils/AppLogger';
import { normalizeMediaUrl } from '../network/VedaApiService';
import {
  KitSection,
  KitSectionPart,
  KitStructure,
  PersistedKitRecordJson,
  PersistedSettingsJson,
  RunnerStats,
  SectionStats
} from '../../model/VedaModels';

const LOG_TAG: string = 'BuildProgressStore';
const STORE_NAME: string = 'gunpla_mate_store';
const KEY_RECORDS: string = 'kit_build_records_v1';
const KEY_SETTINGS: string = 'app_settings_v1';

@ObservedV2
export class KitBuildRecord {
  kitId: string;
  kitName: string;
  lineShortName: string;
  coverUrl: string;
  totalParts: number;
  totalSteps: number;
  totalPages: number;
  @Trace cutPartIds: string[] = [];
  @Trace currentStepIndex: number = 0;
  @Trace currentPageIndex: number = 0;
  @Trace currentSectionId: string = '';
  @Trace elapsedSeconds: number = 0;
  @Trace lastOpenedAt: number = 0;

  constructor(
    kitId: string,
    kitName: string,
    lineShortName: string,
    coverUrl: string,
    totalParts: number,
    totalSteps: number,
    totalPages: number
  ) {
    this.kitId = kitId;
    this.kitName = kitName;
    this.lineShortName = lineShortName;
    this.coverUrl = coverUrl;
    this.totalParts = totalParts;
    this.totalSteps = totalSteps;
    this.totalPages = totalPages;
    this.lastOpenedAt = Date.now();
  }

  toJson(): PersistedKitRecordJson {
    const copiedIds: string[] = [];
    for (let i: number = 0; i < this.cutPartIds.length; i++) {
      copiedIds.push(this.cutPartIds[i]);
    }
    return {
      kitId: this.kitId,
      kitName: this.kitName,
      lineShortName: this.lineShortName,
      coverUrl: this.coverUrl,
      totalParts: this.totalParts,
      totalSteps: this.totalSteps,
      totalPages: this.totalPages,
      cutPartIds: copiedIds,
      currentStepIndex: this.currentStepIndex,
      currentPageIndex: this.currentPageIndex,
      currentSectionId: this.currentSectionId,
      elapsedSeconds: this.elapsedSeconds,
      lastOpenedAt: this.lastOpenedAt
    };
  }

  static fromJson(raw: PersistedKitRecordJson): KitBuildRecord {
    const rec: KitBuildRecord = new KitBuildRecord(
      raw.kitId,
      raw.kitName,
      raw.lineShortName,
      raw.coverUrl ? normalizeMediaUrl(raw.coverUrl) : '',
      raw.totalParts,
      raw.totalSteps,
      raw.totalPages
    );
    const ids: string[] = [];
    if (Array.isArray(raw.cutPartIds)) {
      for (let i: number = 0; i < raw.cutPartIds.length; i++) {
        ids.push(raw.cutPartIds[i]);
      }
    }
    rec.cutPartIds = ids;
    rec.currentStepIndex = raw.currentStepIndex >= 0 ? raw.currentStepIndex : 0;
    rec.currentPageIndex = raw.currentPageIndex >= 0 ? raw.currentPageIndex : 0;
    rec.currentSectionId = raw.currentSectionId ? raw.currentSectionId : '';
    rec.elapsedSeconds = raw.elapsedSeconds >= 0 ? raw.elapsedSeconds : 0;
    rec.lastOpenedAt = raw.lastOpenedAt >= 0 ? raw.lastOpenedAt : Date.now();
    return rec;
  }
}

@ObservedV2
export class BuildProgressStore {
  static readonly instance: BuildProgressStore = new BuildProgressStore();

  @Trace version: number = 0;
  private records: KitBuildRecord[] = [];
  private pref: preferences.Preferences | null = null;
  private initialized: boolean = false;

  private constructor() {}

  init(context: common.Context): void {
    if (this.initialized) {
      return;
    }
    try {
      const options: preferences.Options = { name: STORE_NAME };
      this.pref = preferences.getPreferencesSync(context, options);
      this.loadRecordsFromPref();
      this.loadSettingsFromPref();
      this.initialized = true;
      this.bumpVersion();
    } catch (e) {
      const err: BusinessError = e as BusinessError;
      AppLogger.error(LOG_TAG, 'init preferences failed: %{public}d %{public}s', err.code, err.message);
    }
  }

  private bumpVersion(): void {
    this.version = this.version + 1;
  }

  private loadRecordsFromPref(): void {
    if (!this.pref) {
      return;
    }
    try {
      const rawStr: string = this.pref.getSync(KEY_RECORDS, '[]') as string;
      const parsed: PersistedKitRecordJson[] = JSON.parse(rawStr) as PersistedKitRecordJson[];
      const next: KitBuildRecord[] = [];
      if (Array.isArray(parsed)) {
        for (let i: number = 0; i < parsed.length; i++) {
          if (parsed[i] && parsed[i].kitId) {
            next.push(KitBuildRecord.fromJson(parsed[i]));
          }
        }
      }
      this.records = next;
    } catch (e) {
      const err: BusinessError = e as BusinessError;
      AppLogger.warn(LOG_TAG, 'loadRecordsFromPref failed: %{public}s', err.message);
      this.records = [];
    }
  }

  private loadSettingsFromPref(): void {
    if (!this.pref) {
      return;
    }
    try {
      const rawStr: string = this.pref.getSync(KEY_SETTINGS, '') as string;
      if (rawStr.length === 0) {
        return;
      }
      const parsed: PersistedSettingsJson = JSON.parse(rawStr) as PersistedSettingsJson;
      AppState.instance.isDarkMode = parsed.isDarkMode === true;
      AppState.instance.isLeftHanded = parsed.isLeftHanded === true;
      AppState.instance.autoKeepScreenOn = parsed.autoKeepScreenOn !== false;
      AppState.instance.hapticsEnabled = parsed.hapticsEnabled !== false;
    } catch (e) {
      const err: BusinessError = e as BusinessError;
      AppLogger.warn(LOG_TAG, 'loadSettingsFromPref failed: %{public}s', err.message);
    }
  }

  saveSettings(): void {
    if (!this.pref) {
      return;
    }
    try {
      const payload: PersistedSettingsJson = {
        isDarkMode: AppState.instance.isDarkMode,
        isLeftHanded: AppState.instance.isLeftHanded,
        autoKeepScreenOn: AppState.instance.autoKeepScreenOn,
        hapticsEnabled: AppState.instance.hapticsEnabled
      };
      this.pref.putSync(KEY_SETTINGS, JSON.stringify(payload));
      this.flushAsync();
    } catch (e) {
      const err: BusinessError = e as BusinessError;
      AppLogger.warn(LOG_TAG, 'saveSettings failed: %{public}s', err.message);
    }
  }

  private persistRecords(): void {
    if (!this.pref) {
      return;
    }
    try {
      const arr: PersistedKitRecordJson[] = [];
      for (let i: number = 0; i < this.records.length; i++) {
        arr.push(this.records[i].toJson());
      }
      this.pref.putSync(KEY_RECORDS, JSON.stringify(arr));
      this.flushAsync();
    } catch (e) {
      const err: BusinessError = e as BusinessError;
      AppLogger.warn(LOG_TAG, 'persistRecords failed: %{public}s', err.message);
    }
  }

  private flushAsync(): void {
    if (!this.pref) {
      return;
    }
    this.pref.flush((err: BusinessError) => {
      if (err) {
        AppLogger.debug(LOG_TAG, 'flush error: %{public}d', err.code);
      }
    });
  }

  getRecord(kitId: string): KitBuildRecord | undefined {
    for (let i: number = 0; i < this.records.length; i++) {
      if (this.records[i].kitId === kitId) {
        return this.records[i];
      }
    }
    return undefined;
  }

  ensureKitRecord(
    kitId: string,
    kitName: string,
    lineShortName: string,
    coverUrl: string,
    totalParts: number,
    totalSteps: number,
    totalPages: number
  ): KitBuildRecord {
    const existing: KitBuildRecord | undefined = this.getRecord(kitId);
    if (existing) {
      if (kitName.length > 0) {
        existing.kitName = kitName;
      }
      if (lineShortName.length > 0) {
        existing.lineShortName = lineShortName;
      }
      if (coverUrl.length > 0) {
        existing.coverUrl = coverUrl;
      }
      if (totalParts > 0) {
        existing.totalParts = totalParts;
      }
      if (totalSteps > 0) {
        existing.totalSteps = totalSteps;
      }
      if (totalPages > 0) {
        existing.totalPages = totalPages;
      }
      existing.lastOpenedAt = Date.now();
      this.persistRecords();
      this.bumpVersion();
      return existing;
    }
    const created: KitBuildRecord = new KitBuildRecord(
      kitId,
      kitName,
      lineShortName,
      coverUrl,
      totalParts,
      totalSteps,
      totalPages
    );
    this.records.push(created);
    this.persistRecords();
    this.bumpVersion();
    return created;
  }

  getRecentRecords(): KitBuildRecord[] {
    const copy: KitBuildRecord[] = [];
    for (let i: number = 0; i < this.records.length; i++) {
      copy.push(this.records[i]);
    }
    copy.sort((a: KitBuildRecord, b: KitBuildRecord): number => b.lastOpenedAt - a.lastOpenedAt);
    return copy;
  }

  isPartCut(kitId: string, partId: string): boolean {
    const rec: KitBuildRecord | undefined = this.getRecord(kitId);
    if (!rec) {
      return false;
    }
    return rec.cutPartIds.indexOf(partId) >= 0;
  }

  togglePartCut(kitId: string, partId: string): boolean {
    let rec: KitBuildRecord | undefined = this.getRecord(kitId);
    if (!rec) {
      rec = this.ensureKitRecord(kitId, '', '', '', 0, 0, 0);
    }
    const nextIds: string[] = [];
    let removed: boolean = false;
    for (let i: number = 0; i < rec.cutPartIds.length; i++) {
      if (rec.cutPartIds[i] === partId) {
        removed = true;
      } else {
        nextIds.push(rec.cutPartIds[i]);
      }
    }
    const nowCut: boolean = !removed;
    if (nowCut) {
      nextIds.push(partId);
    }
    rec.cutPartIds = nextIds;
    rec.lastOpenedAt = Date.now();
    this.persistRecords();
    this.bumpVersion();
    return nowCut;
  }

  setPartCut(kitId: string, partId: string, cut: boolean): void {
    const current: boolean = this.isPartCut(kitId, partId);
    if (current !== cut) {
      this.togglePartCut(kitId, partId);
    }
  }

  getCutCount(kitId: string): number {
    const rec: KitBuildRecord | undefined = this.getRecord(kitId);
    return rec ? rec.cutPartIds.length : 0;
  }

  getRunnerStats(kitId: string, structure: KitStructure | null, runnerId: string): RunnerStats {
    let total: number = 0;
    let cut: number = 0;
    if (structure) {
      const rec: KitBuildRecord | undefined = this.getRecord(kitId);
      const cutSet: Set<string> = new Set<string>(rec ? rec.cutPartIds : []);
      for (let i: number = 0; i < structure.sections.length; i++) {
        const sec: KitSection = structure.sections[i];
        for (let j: number = 0; j < sec.parts.length; j++) {
          const part: KitSectionPart = sec.parts[j];
          if (part.runner_id === runnerId) {
            total = total + 1;
            if (cutSet.has(part.id)) {
              cut = cut + 1;
            }
          }
        }
      }
    }
    return {
      runnerId: runnerId,
      total: total,
      cut: cut,
      remaining: total - cut
    };
  }

  getSectionStats(kitId: string, section: KitSection): SectionStats {
    const rec: KitBuildRecord | undefined = this.getRecord(kitId);
    const cutSet: Set<string> = new Set<string>(rec ? rec.cutPartIds : []);
    const total: number = section.parts.length;
    let cut: number = 0;
    for (let i: number = 0; i < section.parts.length; i++) {
      if (cutSet.has(section.parts[i].id)) {
        cut = cut + 1;
      }
    }
    return {
      sectionId: section.id,
      total: total,
      cut: cut,
      remaining: total - cut
    };
  }

  updatePosition(kitId: string, stepIdx: number, pageIdx: number, sectionId: string): void {
    const rec: KitBuildRecord | undefined = this.getRecord(kitId);
    if (!rec) {
      return;
    }
    rec.currentStepIndex = stepIdx >= 0 ? stepIdx : 0;
    rec.currentPageIndex = pageIdx >= 0 ? pageIdx : 0;
    rec.currentSectionId = sectionId;
    rec.lastOpenedAt = Date.now();
    this.persistRecords();
    this.bumpVersion();
  }

  addElapsedSeconds(kitId: string, delta: number, flushDisk: boolean): void {
    const rec: KitBuildRecord | undefined = this.getRecord(kitId);
    if (!rec || delta <= 0) {
      return;
    }
    rec.elapsedSeconds = rec.elapsedSeconds + delta;
    if (flushDisk) {
      rec.lastOpenedAt = Date.now();
      this.persistRecords();
    }
  }
}
