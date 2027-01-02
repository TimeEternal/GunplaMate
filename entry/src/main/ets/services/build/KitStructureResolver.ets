import {
  KitManualPartRef,
  KitManualStep,
  KitRunner,
  KitSection,
  KitSectionPart,
  KitStructure,
  ResolvedPartItem,
  RunnerShortcutChip,
  RunnerStats
} from '../../model/VedaModels';
import { BuildProgressStore } from '../storage/BuildProgressStore';

const MAX_INDEXED_STRUCTURES: number = 8;

interface CachedStructureEntry {
  source: KitStructure;
  index: KitStructureIndex;
}

class KitStructureIndex {
  readonly runnersById: Map<string, KitRunner> = new Map<string, KitRunner>();
  readonly sectionsById: Map<string, KitSection> = new Map<string, KitSection>();
  readonly partsById: Map<string, KitSectionPart> = new Map<string, KitSectionPart>();
  readonly sectionNameByPartId: Map<string, string> = new Map<string, string>();
  readonly partsByRunnerId: Map<string, KitSectionPart[]> = new Map<string, KitSectionPart[]>();
  readonly runnerIds: string[] = [];
  readonly totalPartsCount: number;

  constructor(structure: KitStructure) {
    for (let i: number = 0; i < structure.runners.length; i++) {
      const r: KitRunner = structure.runners[i];
      this.runnersById.set(r.id, r);
      this.runnerIds.push(r.id);
    }

    let count: number = 0;
    for (let s: number = 0; s < structure.sections.length; s++) {
      const sec: KitSection = structure.sections[s];
      this.sectionsById.set(sec.id, sec);
      count = count + sec.parts.length;
      for (let p: number = 0; p < sec.parts.length; p++) {
        const part: KitSectionPart = sec.parts[p];
        this.partsById.set(part.id, part);
        this.sectionNameByPartId.set(part.id, sec.name);
        if (part.runner_id && part.runner_id.length > 0) {
          let list: KitSectionPart[] | undefined = this.partsByRunnerId.get(part.runner_id);
          if (!list) {
            list = [];
            this.partsByRunnerId.set(part.runner_id, list);
            if (!this.runnersById.has(part.runner_id)) {
              this.runnerIds.push(part.runner_id);
            }
          }
          list.push(part);
        }
      }
    }
    this.totalPartsCount = count;
  }
}

export class KitStructureResolver {
  private static indexSlots: CachedStructureEntry[] = [];

  private static getIndex(structure: KitStructure | null): KitStructureIndex | null {
    if (!structure) {
      return null;
    }
    for (let i: number = 0; i < KitStructureResolver.indexSlots.length; i++) {
      if (KitStructureResolver.indexSlots[i].source === structure) {
        return KitStructureResolver.indexSlots[i].index;
      }
    }
    const built: KitStructureIndex = new KitStructureIndex(structure);
    if (KitStructureResolver.indexSlots.length >= MAX_INDEXED_STRUCTURES) {
      KitStructureResolver.indexSlots.shift();
    }
    KitStructureResolver.indexSlots.push({ source: structure, index: built });
    return built;
  }

  static formatPartCode(runnerLabel: string, partLabel: string): string {
    return runnerLabel.length > 0 ? `${runnerLabel}-${partLabel}` : partLabel;
  }

  static findRunnerById(structure: KitStructure | null, runnerId: string | null): KitRunner | null {
    if (!structure || !runnerId || runnerId.length === 0) {
      return null;
    }
    const idx: KitStructureIndex | null = KitStructureResolver.getIndex(structure);
    if (!idx) {
      return null;
    }
    const found: KitRunner | undefined = idx.runnersById.get(runnerId);
    return found ? found : null;
  }

  static findPartById(structure: KitStructure | null, partId: string): KitSectionPart | null {
    if (!structure || partId.length === 0) {
      return null;
    }
    const idx: KitStructureIndex | null = KitStructureResolver.getIndex(structure);
    if (!idx) {
      return null;
    }
    const found: KitSectionPart | undefined = idx.partsById.get(partId);
    return found ? found : null;
  }

  static findSectionById(structure: KitStructure | null, sectionId: string | null): KitSection | null {
    if (!structure || !sectionId || sectionId.length === 0) {
      return null;
    }
    const idx: KitStructureIndex | null = KitStructureResolver.getIndex(structure);
    if (!idx) {
      return null;
    }
    const found: KitSection | undefined = idx.sectionsById.get(sectionId);
    return found ? found : null;
  }

  static getPartsOnRunner(structure: KitStructure | null, runnerId: string): KitSectionPart[] {
    if (!structure || runnerId.length === 0) {
      return [];
    }
    const idx: KitStructureIndex | null = KitStructureResolver.getIndex(structure);
    if (!idx) {
      return [];
    }
    const found: KitSectionPart[] | undefined = idx.partsByRunnerId.get(runnerId);
    return found ? found : [];
  }

  static getTotalPartsCount(structure: KitStructure | null): number {
    const idx: KitStructureIndex | null = KitStructureResolver.getIndex(structure);
    return idx ? idx.totalPartsCount : 0;
  }

  static computeRunnerStats(
    structure: KitStructure | null,
    runnerId: string,
    cutSet: Set<string>
  ): RunnerStats {
    const parts: KitSectionPart[] = KitStructureResolver.getPartsOnRunner(structure, runnerId);
    const total: number = parts.length;
    let cut: number = 0;
    for (let i: number = 0; i < total; i++) {
      if (cutSet.has(parts[i].id)) {
        cut = cut + 1;
      }
    }
    return {
      runnerId: runnerId,
      total: total,
      cut: cut,
      remaining: total - cut
    };
  }

  static computeAllRunnerStats(
    structure: KitStructure | null,
    cutSet: Set<string>
  ): Map<string, RunnerStats> {
    const out: Map<string, RunnerStats> = new Map<string, RunnerStats>();
    const idx: KitStructureIndex | null = KitStructureResolver.getIndex(structure);
    if (!idx) {
      return out;
    }
    for (let i: number = 0; i < idx.runnerIds.length; i++) {
      const rid: string = idx.runnerIds[i];
      const parts: KitSectionPart[] | undefined = idx.partsByRunnerId.get(rid);
      const total: number = parts ? parts.length : 0;
      let cut: number = 0;
      if (parts) {
        for (let p: number = 0; p < total; p++) {
          if (cutSet.has(parts[p].id)) {
            cut = cut + 1;
          }
        }
      }
      out.set(rid, {
        runnerId: rid,
        total: total,
        cut: cut,
        remaining: total - cut
      });
    }
    return out;
  }

  static resolveStepParts(structure: KitStructure | null, step: KitManualStep | null): ResolvedPartItem[] {
    if (!step) {
      return [];
    }
    const idx: KitStructureIndex | null = KitStructureResolver.getIndex(structure);
    const out: ResolvedPartItem[] = [];
    const seen: Set<string> = new Set<string>();

    if (step.manual_parts && step.manual_parts.length > 0) {
      for (let i: number = 0; i < step.manual_parts.length; i++) {
        const ref: KitManualPartRef = step.manual_parts[i];
        const partId: string = ref.kit_part_id ? ref.kit_part_id : ref.id;
        if (seen.has(partId)) {
          continue;
        }
        const structPart: KitSectionPart | null = (ref.kit_part_id && idx)
          ? (idx.partsById.get(ref.kit_part_id) ? (idx.partsById.get(ref.kit_part_id) as KitSectionPart) : null)
          : null;
        if (structPart) {
          seen.add(structPart.id);
          const runner: KitRunner | undefined = (idx && structPart.runner_id)
            ? idx.runnersById.get(structPart.runner_id)
            : undefined;
          const rLabel: string = runner ? runner.label : '';
          const secName: string = (idx && idx.sectionNameByPartId.has(structPart.id))
            ? (idx.sectionNameByPartId.get(structPart.id) as string)
            : '';
          const fallbackCode: string = KitStructureResolver.formatPartCode(rLabel, structPart.label);
          out.push({
            part: structPart,
            runnerLabel: rLabel,
            displayCode: ref.number && ref.number.length > 0 ? ref.number : fallbackCode,
            quantity: ref.quantity > 0 ? ref.quantity : structPart.quantity,
            sectionName: secName
          });
        } else {
          seen.add(ref.id);
          const fallbackRunner: KitRunner | undefined = (idx && ref.runner_id)
            ? idx.runnersById.get(ref.runner_id)
            : undefined;
          const synthPart: KitSectionPart = {
            id: ref.id,
            label: ref.number,
            note: null,
            source: 'manual_step',
            quantity: ref.quantity > 0 ? ref.quantity : 1,
            runner_id: ref.runner_id,
            section_id: step.section_id ? step.section_id : '',
            subsection_id: null,
            runner_part_id: null,
            runner_regions: [],
            preview_image_path: null
          };
          out.push({
            part: synthPart,
            runnerLabel: fallbackRunner ? fallbackRunner.label : '',
            displayCode: ref.number,
            quantity: synthPart.quantity,
            sectionName: step.manual_section_name ? step.manual_section_name : ''
          });
        }
      }
    }

    if (step.part_ids && step.part_ids.length > 0 && idx) {
      for (let i: number = 0; i < step.part_ids.length; i++) {
        const pid: string = step.part_ids[i];
        if (seen.has(pid)) {
          continue;
        }
        const structPart: KitSectionPart | undefined = idx.partsById.get(pid);
        if (structPart) {
          seen.add(structPart.id);
          const runner: KitRunner | undefined = structPart.runner_id
            ? idx.runnersById.get(structPart.runner_id)
            : undefined;
          const rLabel: string = runner ? runner.label : '';
          const secName: string = idx.sectionNameByPartId.has(structPart.id)
            ? (idx.sectionNameByPartId.get(structPart.id) as string)
            : '';
          out.push({
            part: structPart,
            runnerLabel: rLabel,
            displayCode: KitStructureResolver.formatPartCode(rLabel, structPart.label),
            quantity: structPart.quantity,
            sectionName: secName
          });
        }
      }
    }
    return out;
  }

  static resolveSectionParts(
    structure: KitStructure | null,
    section: KitSection | null,
    filterRunnerId: string
  ): ResolvedPartItem[] {
    if (!section) {
      return [];
    }
    const idx: KitStructureIndex | null = KitStructureResolver.getIndex(structure);
    const out: ResolvedPartItem[] = [];
    for (let i: number = 0; i < section.parts.length; i++) {
      const p: KitSectionPart = section.parts[i];
      if (filterRunnerId.length > 0 && p.runner_id !== filterRunnerId) {
        continue;
      }
      const runner: KitRunner | undefined = (idx && p.runner_id)
        ? idx.runnersById.get(p.runner_id)
        : undefined;
      const rLabel: string = runner ? runner.label : '';
      out.push({
        part: p,
        runnerLabel: rLabel,
        displayCode: KitStructureResolver.formatPartCode(rLabel, p.label),
        quantity: p.quantity,
        sectionName: section.name
      });
    }
    return out;
  }

  static buildRunnerShortcuts(
    kitId: string,
    store: BuildProgressStore,
    items: ResolvedPartItem[]
  ): RunnerShortcutChip[] {
    const order: string[] = [];
    const counts: Map<string, number> = new Map<string, number>();
    const uncuts: Map<string, number> = new Map<string, number>();
    const labels: Map<string, string> = new Map<string, string>();
    for (let i: number = 0; i < items.length; i++) {
      const it: ResolvedPartItem = items[i];
      const rid: string | null = it.part.runner_id;
      if (!rid || rid.length === 0) {
        continue;
      }
      if (!counts.has(rid)) {
        order.push(rid);
        counts.set(rid, 0);
        uncuts.set(rid, 0);
        labels.set(rid, it.runnerLabel.length > 0 ? it.runnerLabel : '?');
      }
      counts.set(rid, (counts.get(rid) as number) + 1);
      if (!store.isPartCut(kitId, it.part.id)) {
        uncuts.set(rid, (uncuts.get(rid) as number) + 1);
      }
    }
    const chips: RunnerShortcutChip[] = [];
    for (let i: number = 0; i < order.length; i++) {
      const rid: string = order[i];
      chips.push({
        runnerId: rid,
        runnerLabel: labels.get(rid) as string,
        count: counts.get(rid) as number,
        uncutCount: uncuts.get(rid) as number
      });
    }
    return chips;
  }

  static countCutInList(kitId: string, store: BuildProgressStore, items: ResolvedPartItem[]): number {
    let count: number = 0;
    for (let i: number = 0; i < items.length; i++) {
      if (store.isPartCut(kitId, items[i].part.id)) {
        count = count + 1;
      }
    }
    return count;
  }

  static allPartsCut(kitId: string, store: BuildProgressStore, items: ResolvedPartItem[]): boolean {
    if (items.length === 0) {
      return true;
    }
    return KitStructureResolver.countCutInList(kitId, store, items) === items.length;
  }
}
