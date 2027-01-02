import { preferences } from '@kit.ArkData';
import { common } from '@kit.AbilityKit';
import { BusinessError } from '@kit.BasicServicesKit';
import { AppState } from '../../theme/GunplaTheme';
import { AppLogger } from '../../utils/AppLogger';
import { normalizeMediaUrl } from '../network/VedaApiService';
import { KitStructureResolver } from '../build/KitStructureResolver';
import {
  KitSection,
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
const MAX_STORED_RECORDS: number = 100;
const EMPTY_CUT_SET: Set<string> = new Set<string>();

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

  private cutIdSet: Set<string> = new Set<string>();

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

  hasCutPart(partId: string): boolean {
    return this.cutIdSet.has(partId);
  }

  getCutSet(): Set<string> {
    return this.cutIdSet;
  }

  replaceCutPartIds(ids: string[]): void {
    const nextIds: string[] = [];
    const nextSet: Set<string> = new Set<string>();
    for (let i: number = 0; i < ids.length; i++) {
      const id: string = ids[i];
      if (!nextSet.has(id)) {
        nextSet.add(id);
        nextIds.push(id);
      }
    }
    this.cutIdSet = nextSet;
    this.cutPartIds = nextIds;
  }

  toggleCutPart(partId: string): boolean {
    const nowCut: boolean = !this.cutIdSet.has(partId);
    const nextIds: string[] = [];
    if (nowCut) {
      for (let i: number = 0; i < this.cutPartIds.length; i++) {
        nextIds.push(this.cutPartIds[i]);
      }
      nextIds.push(partId);
      this.cutIdSet.add(partId);
    } else {
      for (let i: number = 0; i < this.cutPartIds.length; i++) {
        if (this.cutPartIds[i] !== partId) {
          nextIds.push(this.cutPartIds[i]);
        }
      }
      this.cutIdSet.delete(partId);
    }
    this.cutPartIds = nextIds;
    return nowCut;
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
    if (Array.isArray(raw.cutPartIds)) {
      rec.replaceCutPartIds(raw.cutPartIds);
    }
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
  private recordsById: Map<string, KitBuildRecord> = new Map<string, KitBuildRecord>();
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

  private rebuildRecordIndex(): void {
    if (this.records.length > MAX_STORED_RECORDS) {
      this.records.sort((a: KitBuildRecord, b: KitBuildRecord): number => b.lastOpenedAt - a.lastOpenedAt);
      this.records = this.records.slice(0, MAX_STORED_RECORDS);
    }
    const map: Map<string, KitBuildRecord> = new Map<string, KitBuildRecord>();
    for (let i: number = 0; i < this.records.length; i++) {
      map.set(this.records[i].kitId, this.records[i]);
    }
    this.recordsById = map;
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
      this.rebuildRecordIndex();
    } catch (e) {
      const err: BusinessError = e as BusinessError;
      AppLogger.warn(LOG_TAG, 'loadRecordsFromPref failed: %{public}s', err.message);
      this.records = [];
      this.recordsById.clear();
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
    return this.recordsById.get(kitId);
  }

  getCutSet(kitId: string): Set<string> {
    const rec: KitBuildRecord | undefined = this.recordsById.get(kitId);
    return rec ? rec.getCutSet() : EMPTY_CUT_SET;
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
    const normalizedCover: string = coverUrl.length > 0 ? normalizeMediaUrl(coverUrl) : '';
    const existing: KitBuildRecord | undefined = this.getRecord(kitId);
    if (existing) {
      if (kitName.length > 0) {
        existing.kitName = kitName;
      }
      if (lineShortName.length > 0) {
        existing.lineShortName = lineShortName;
      }
      if (normalizedCover.length > 0) {
        existing.coverUrl = normalizedCover;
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
      normalizedCover,
      totalParts,
      totalSteps,
      totalPages
    );
    this.records.push(created);
    this.rebuildRecordIndex();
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
    const rec: KitBuildRecord | undefined = this.recordsById.get(kitId);
    return rec ? rec.hasCutPart(partId) : false;
  }

  togglePartCut(kitId: string, partId: string): boolean {
    let rec: KitBuildRecord | undefined = this.getRecord(kitId);
    if (!rec) {
      rec = this.ensureKitRecord(kitId, '', '', '', 0, 0, 0);
    }
    const nowCut: boolean = rec.toggleCutPart(partId);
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
    const rec: KitBuildRecord | undefined = this.recordsById.get(kitId);
    return rec ? rec.cutPartIds.length : 0;
  }

  getRunnerStats(kitId: string, structure: KitStructure | null, runnerId: string): RunnerStats {
    return KitStructureResolver.computeRunnerStats(structure, runnerId, this.getCutSet(kitId));
  }

  getSectionStats(kitId: string, section: KitSection): SectionStats {
    const cutSet: Set<string> = this.getCutSet(kitId);
    const total: number = section.parts.length;
    let cut: number = 0;
    for (let i: number = 0; i < total; i++) {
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
