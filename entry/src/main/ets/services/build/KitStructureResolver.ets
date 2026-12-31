import {
  KitManualPartRef,
  KitManualStep,
  KitRunner,
  KitSection,
  KitSectionPart,
  KitStructure,
  ResolvedPartItem,
  RunnerShortcutChip
} from '../../model/VedaModels';
import { BuildProgressStore } from '../storage/BuildProgressStore';

export class KitStructureResolver {
  static findRunnerById(structure: KitStructure | null, runnerId: string | null): KitRunner | null {
    if (!structure || !runnerId || runnerId.length === 0) {
      return null;
    }
    for (let i: number = 0; i < structure.runners.length; i++) {
      if (structure.runners[i].id === runnerId) {
        return structure.runners[i];
      }
    }
    return null;
  }

  static findPartById(structure: KitStructure | null, partId: string): KitSectionPart | null {
    if (!structure) {
      return null;
    }
    for (let i: number = 0; i < structure.sections.length; i++) {
      const sec: KitSection = structure.sections[i];
      for (let j: number = 0; j < sec.parts.length; j++) {
        if (sec.parts[j].id === partId) {
          return sec.parts[j];
        }
      }
    }
    return null;
  }

  static findSectionById(structure: KitStructure | null, sectionId: string | null): KitSection | null {
    if (!structure || !sectionId || sectionId.length === 0) {
      return null;
    }
    for (let i: number = 0; i < structure.sections.length; i++) {
      if (structure.sections[i].id === sectionId) {
        return structure.sections[i];
      }
    }
    return null;
  }

  static getPartsOnRunner(structure: KitStructure | null, runnerId: string): KitSectionPart[] {
    const parts: KitSectionPart[] = [];
    if (!structure) {
      return parts;
    }
    for (let i: number = 0; i < structure.sections.length; i++) {
      const sec: KitSection = structure.sections[i];
      for (let j: number = 0; j < sec.parts.length; j++) {
        if (sec.parts[j].runner_id === runnerId) {
          parts.push(sec.parts[j]);
        }
      }
    }
    return parts;
  }

  static getTotalPartsCount(structure: KitStructure | null): number {
    if (!structure) {
      return 0;
    }
    let total: number = 0;
    for (let i: number = 0; i < structure.sections.length; i++) {
      total = total + structure.sections[i].parts.length;
    }
    return total;
  }

  static resolveStepParts(structure: KitStructure | null, step: KitManualStep | null): ResolvedPartItem[] {
    if (!step) {
      return [];
    }
    const out: ResolvedPartItem[] = [];
    const seen: Set<string> = new Set<string>();

    if (step.manual_parts && step.manual_parts.length > 0) {
      for (let i: number = 0; i < step.manual_parts.length; i++) {
        const ref: KitManualPartRef = step.manual_parts[i];
        const partId: string = ref.kit_part_id ? ref.kit_part_id : ref.id;
        if (seen.has(partId)) {
          continue;
        }
        const structPart: KitSectionPart | null = ref.kit_part_id
          ? KitStructureResolver.findPartById(structure, ref.kit_part_id)
          : null;
        if (structPart) {
          seen.add(structPart.id);
          const runner: KitRunner | null = KitStructureResolver.findRunnerById(structure, structPart.runner_id);
          const rLabel: string = runner ? runner.label : '';
          const sec: KitSection | null = KitStructureResolver.findSectionById(structure, structPart.section_id);
          const fallbackCode: string = rLabel.length > 0 ? `${rLabel}-${structPart.label}` : structPart.label;
          out.push({
            part: structPart,
            runnerLabel: rLabel,
            displayCode: ref.number && ref.number.length > 0 ? ref.number : fallbackCode,
            quantity: ref.quantity > 0 ? ref.quantity : structPart.quantity,
            sectionName: sec ? sec.name : ''
          });
        } else {
          seen.add(ref.id);
          const fallbackRunner: KitRunner | null = KitStructureResolver.findRunnerById(structure, ref.runner_id);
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

    if (step.part_ids && step.part_ids.length > 0) {
      for (let i: number = 0; i < step.part_ids.length; i++) {
        const pid: string = step.part_ids[i];
        if (seen.has(pid)) {
          continue;
        }
        const structPart: KitSectionPart | null = KitStructureResolver.findPartById(structure, pid);
        if (structPart) {
          seen.add(structPart.id);
          const runner: KitRunner | null = KitStructureResolver.findRunnerById(structure, structPart.runner_id);
          const rLabel: string = runner ? runner.label : '';
          const sec: KitSection | null = KitStructureResolver.findSectionById(structure, structPart.section_id);
          out.push({
            part: structPart,
            runnerLabel: rLabel,
            displayCode: rLabel.length > 0 ? `${rLabel}-${structPart.label}` : structPart.label,
            quantity: structPart.quantity,
            sectionName: sec ? sec.name : ''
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
    const out: ResolvedPartItem[] = [];
    for (let i: number = 0; i < section.parts.length; i++) {
      const p: KitSectionPart = section.parts[i];
      if (filterRunnerId.length > 0 && p.runner_id !== filterRunnerId) {
        continue;
      }
      const runner: KitRunner | null = KitStructureResolver.findRunnerById(structure, p.runner_id);
      const rLabel: string = runner ? runner.label : '';
      out.push({
        part: p,
        runnerLabel: rLabel,
        displayCode: rLabel.length > 0 ? `${rLabel}-${p.label}` : p.label,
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
