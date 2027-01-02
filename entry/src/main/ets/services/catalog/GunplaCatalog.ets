import {
  DiscoverKitSummary,
  DiscoverKitsQuery,
  DiscoverKitsResponse
} from '../../model/VedaModels';
import {
  BoundedLruCache,
  MediaUrlResolver,
  VedaApiService
} from '../network/VedaApiService';

export interface GradeDescriptor {
  id: string;
  shortCode: string;
  canonicalLineName: string;
  defaultScale: string;
  aliases: string[];
}

export interface CatalogFilterChip {
  id: string;
  label: string;
  sort: string;
  lines: string[] | null;
  scales: string[] | null;
  series: string[] | null;
  exclusivity: string[] | null;
}

export interface QuickDemoKitSpec {
  kitId: string;
  shortName: string;
  line: string;
  modeTag: string;
}

export interface IndexedCatalogKit {
  kit: DiscoverKitSummary;
  coverThumbUrl: string;
  lineLabel: string;
  spacedSearchKey: string;
  compactSearchKey: string;
}

export interface ParsedQueryToken {
  raw: string;
  compact: string;
}

export interface CatalogPageResult {
  items: IndexedCatalogKit[];
  totalCount: number;
}

export const DEFAULT_CATALOG_PAGE_SIZE: number = 16;
const MAX_CACHED_QUERY_PAGES: number = 16;

export const GRADE_DESCRIPTORS: GradeDescriptor[] = [
  {
    id: 'hg',
    shortCode: 'HG',
    canonicalLineName: 'High Grade',
    defaultScale: '1/144',
    aliases: ['hg', 'highgrade', 'hguc', 'hgce', 'hgtwfm', 'hgibo', 'hgbf', 'hgbd', 'hggto']
  },
  {
    id: 'rg',
    shortCode: 'RG',
    canonicalLineName: 'Real Grade',
    defaultScale: '1/144',
    aliases: ['rg', 'realgrade']
  },
  {
    id: 'mg',
    shortCode: 'MG',
    canonicalLineName: 'Master Grade',
    defaultScale: '1/100',
    aliases: ['mg', 'mastergrade', 'mgex', 'verka']
  },
  {
    id: 'pg',
    shortCode: 'PG',
    canonicalLineName: 'Perfect Grade',
    defaultScale: '1/60',
    aliases: ['pg', 'perfectgrade', 'pgu']
  },
  {
    id: 'mgsd',
    shortCode: 'MGSD',
    canonicalLineName: 'MGSD',
    defaultScale: 'SD',
    aliases: ['mgsd']
  },
  {
    id: 'fm',
    shortCode: 'FM',
    canonicalLineName: 'Full Mechanics',
    defaultScale: '1/100',
    aliases: ['fm', 'fullmechanics', 're100']
  },
  {
    id: 'eg',
    shortCode: 'EG',
    canonicalLineName: 'Entry Grade',
    defaultScale: '1/144',
    aliases: ['eg', 'entrygrade']
  },
  {
    id: 'sd',
    shortCode: 'SD',
    canonicalLineName: 'SD',
    defaultScale: 'SD',
    aliases: ['sd', 'sdcs', 'sdex', 'bb战士']
  }
];

export const CATALOG_FILTER_CHIPS: CatalogFilterChip[] = [
  { id: 'trending', label: '热门精选', sort: 'likes-desc', lines: null, scales: null, series: null, exclusivity: null },
  { id: 'hg', label: 'HG', sort: 'likes-desc', lines: ['High Grade'], scales: null, series: null, exclusivity: null },
  { id: 'rg', label: 'RG', sort: 'likes-desc', lines: ['Real Grade'], scales: null, series: null, exclusivity: null },
  { id: 'mg', label: 'MG', sort: 'likes-desc', lines: ['Master Grade'], scales: null, series: null, exclusivity: null },
  { id: 'pg', label: 'PG', sort: 'likes-desc', lines: ['Perfect Grade'], scales: null, series: null, exclusivity: null },
  { id: 'mgsd', label: 'MGSD', sort: 'likes-desc', lines: ['MGSD'], scales: null, series: null, exclusivity: null },
  { id: 'fm', label: 'FM', sort: 'likes-desc', lines: ['Full Mechanics'], scales: null, series: null, exclusivity: null },
  { id: 'eg', label: 'EG', sort: 'likes-desc', lines: ['Entry Grade'], scales: null, series: null, exclusivity: null },
  { id: 'parts', label: '零件最多', sort: 'parts-most', lines: null, scales: null, series: null, exclusivity: null },
  { id: 'newest', label: '最新发售', sort: 'date-newest', lines: null, scales: null, series: null, exclusivity: null }
];

export const QUICK_DEMO_KITS: QuickDemoKitSpec[] = [
  { kitId: 'adf8d706-6c65-4cf1-8790-44d1279eade2', shortName: '异灵高达', line: 'HG', modeTag: '单步精拼 · 90步' },
  { kitId: 'bfc5977c-1632-4626-a5b0-036b6113221a', shortName: '风灵高达', line: 'HG', modeTag: '单步精拼 · 74步' },
  { kitId: 'd5fec08e-7c2d-475e-99cf-cabcafb05752', shortName: '海牛高达', line: 'RG', modeTag: '说明书 + 部位' },
  { kitId: '07f9b098-fb6d-4985-ab92-62d49cbbbe72', shortName: '元祖 2.0', line: 'RG', modeTag: '说明书 + 部位' }
];

function foldCodePoint(code: number): number {
  if (code === 0x3000 || code === 0x00A0) {
    return 32;
  }
  let c: number = code;
  if (c >= 0xFF01 && c <= 0xFF5E) {
    c = c - 0xFEE0;
  }
  if (c >= 65 && c <= 90) {
    c = c + 32;
  }
  return c;
}

function isFoldedWhitespace(code: number): boolean {
  return foldCodePoint(code) <= 32;
}

function containsFoldedWhitespace(text: string): boolean {
  for (let i: number = 0; i < text.length; i++) {
    if (isFoldedWhitespace(text.charCodeAt(i))) {
      return true;
    }
  }
  return false;
}

function isSeparatorCode(code: number): boolean {
  return code <= 32 ||
    code === 45 || // -
    code === 95 || // _
    code === 47 || // /
    code === 46 || // .
    code === 183 || // ·
    code === 58 || // :
    code === 40 || // (
    code === 41 || // )
    code === 91 || // [
    code === 93 || // ]
    code === 12304 || // 【
    code === 12305; // 】
}

export class CatalogSearchEngine {
  static trimQuery(raw: string): string {
    if (raw.length === 0) {
      return '';
    }
    let start: number = 0;
    let end: number = raw.length;
    while (start < end && isFoldedWhitespace(raw.charCodeAt(start))) {
      start = start + 1;
    }
    while (end > start && isFoldedWhitespace(raw.charCodeAt(end - 1))) {
      end = end - 1;
    }
    return raw.slice(start, end);
  }

  static normalizeSpaced(raw: string): string {
    if (raw.length === 0) {
      return '';
    }
    const chars: string[] = [];
    let prevSpace: boolean = true;
    for (let i: number = 0; i < raw.length; i++) {
      const c: number = foldCodePoint(raw.charCodeAt(i));
      if (isSeparatorCode(c)) {
        if (!prevSpace) {
          chars.push(' ');
          prevSpace = true;
        }
      } else {
        chars.push(String.fromCharCode(c));
        prevSpace = false;
      }
    }
    if (chars.length > 0 && chars[chars.length - 1] === ' ') {
      chars.pop();
    }
    return chars.join('');
  }

  static normalizeCompact(raw: string): string {
    if (raw.length === 0) {
      return '';
    }
    const chars: string[] = [];
    for (let i: number = 0; i < raw.length; i++) {
      const c: number = foldCodePoint(raw.charCodeAt(i));
      if (!isSeparatorCode(c)) {
        chars.push(String.fromCharCode(c));
      }
    }
    return chars.join('');
  }

  static findFilterChip(chipId: string): CatalogFilterChip {
    for (let i: number = 0; i < CATALOG_FILTER_CHIPS.length; i++) {
      if (CATALOG_FILTER_CHIPS[i].id === chipId) {
        return CATALOG_FILTER_CHIPS[i];
      }
    }
    return CATALOG_FILTER_CHIPS[0];
  }

  static findGradeForKit(kit: DiscoverKitSummary): GradeDescriptor | null {
    if (!kit.product_line) {
      return null;
    }
    const lineLower: string = kit.product_line.name ? kit.product_line.name.trim().toLowerCase() : '';
    const shortLower: string = kit.product_line.short_name ? kit.product_line.short_name.trim().toLowerCase() : '';
    for (let i: number = 0; i < GRADE_DESCRIPTORS.length; i++) {
      const g: GradeDescriptor = GRADE_DESCRIPTORS[i];
      if (lineLower.length > 0 && g.canonicalLineName.toLowerCase() === lineLower) {
        return g;
      }
      if (shortLower.length > 0 && g.shortCode.toLowerCase() === shortLower) {
        return g;
      }
    }
    return null;
  }

  static resolveGradeByAlias(token: string): GradeDescriptor | null {
    const compact: string = CatalogSearchEngine.normalizeCompact(token);
    if (compact.length === 0) {
      return null;
    }
    for (let i: number = 0; i < GRADE_DESCRIPTORS.length; i++) {
      const g: GradeDescriptor = GRADE_DESCRIPTORS[i];
      if (g.shortCode.toLowerCase() === compact ||
        CatalogSearchEngine.normalizeCompact(g.canonicalLineName) === compact) {
        return g;
      }
      for (let j: number = 0; j < g.aliases.length; j++) {
        if (CatalogSearchEngine.normalizeCompact(g.aliases[j]) === compact) {
          return g;
        }
      }
    }
    return null;
  }

  static indexKit(
    kit: DiscoverKitSummary,
    mediaResolver: MediaUrlResolver = MediaUrlResolver.defaultResolver
  ): IndexedCatalogKit {
    let lineLabel: string = 'KIT';
    if (kit.product_line) {
      if (kit.product_line.short_name && kit.product_line.short_name.length > 0) {
        lineLabel = kit.product_line.short_name;
      } else if (kit.product_line.name && kit.product_line.name.length > 0) {
        lineLabel = kit.product_line.name;
      }
    }
    const coverThumbUrl: string = mediaResolver.resolveKitCoverUrl(kit.cover_image_url, kit.box_art_url);
    const segments: string[] = [kit.name];
    if (kit.product_line) {
      if (kit.product_line.short_name) {
        segments.push(kit.product_line.short_name);
      }
      if (kit.product_line.name) {
        segments.push(kit.product_line.name);
      }
      if (kit.product_line.scale) {
        segments.push(kit.product_line.scale);
      }
      if (kit.product_line.brand && kit.product_line.brand.name) {
        segments.push(kit.product_line.brand.name);
      }
    }
    if (kit.series && kit.series.name) {
      segments.push(kit.series.name);
    }
    if (kit.barcode) {
      segments.push(kit.barcode);
    }
    if (kit.release_date) {
      segments.push(kit.release_date);
    }
    const grade: GradeDescriptor | null = CatalogSearchEngine.findGradeForKit(kit);
    if (grade) {
      for (let i: number = 0; i < grade.aliases.length; i++) {
        segments.push(grade.aliases[i]);
      }
    }
    if (kit.p_bandai) {
      segments.push('p-bandai pb 限定 网限');
    }
    if (kit.gundam_base) {
      segments.push('gundam-base gb 高达基地 基地限定');
    }
    if (kit.option_parts) {
      segments.push('option-parts 配件包 武器包');
    }
    const combined: string = segments.join(' ');
    return {
      kit: kit,
      coverThumbUrl: coverThumbUrl,
      lineLabel: lineLabel,
      spacedSearchKey: CatalogSearchEngine.normalizeSpaced(combined),
      compactSearchKey: CatalogSearchEngine.normalizeCompact(combined)
    };
  }

  static parseQueryTokens(rawQuery: string): ParsedQueryToken[] {
    if (rawQuery.length === 0) {
      return [];
    }
    const tokens: ParsedQueryToken[] = [];
    let start: number = -1;
    for (let i: number = 0; i < rawQuery.length; i++) {
      if (isFoldedWhitespace(rawQuery.charCodeAt(i))) {
        if (start !== -1) {
          const seg: string = rawQuery.slice(start, i);
          const compact: string = CatalogSearchEngine.normalizeCompact(seg);
          if (compact.length > 0) {
            tokens.push({
              raw: CatalogSearchEngine.normalizeSpaced(seg),
              compact: compact
            });
          }
          start = -1;
        }
      } else if (start === -1) {
        start = i;
      }
    }
    if (start !== -1) {
      const tail: string = rawQuery.slice(start);
      const compact: string = CatalogSearchEngine.normalizeCompact(tail);
      if (compact.length > 0) {
        tokens.push({
          raw: CatalogSearchEngine.normalizeSpaced(tail),
          compact: compact
        });
      }
    }
    return tokens;
  }

  static filterIndexedKits(items: IndexedCatalogKit[], rawQuery: string): IndexedCatalogKit[] {
    const tokens: ParsedQueryToken[] = CatalogSearchEngine.parseQueryTokens(rawQuery);
    if (tokens.length === 0 || items.length === 0) {
      return items;
    }
    const out: IndexedCatalogKit[] = [];
    for (let i: number = 0; i < items.length; i++) {
      const entry: IndexedCatalogKit = items[i];
      let allMatch: boolean = true;
      for (let t: number = 0; t < tokens.length; t++) {
        const tok: ParsedQueryToken = tokens[t];
        const hitSpaced: boolean = tok.raw.length > 0 && entry.spacedSearchKey.indexOf(tok.raw) >= 0;
        const hitCompact: boolean = !hitSpaced && entry.compactSearchKey.indexOf(tok.compact) >= 0;
        if (!hitSpaced && !hitCompact) {
          allMatch = false;
          break;
        }
      }
      if (allMatch) {
        out.push(entry);
      }
    }
    return out;
  }
}

function buildQueryCacheKey(query: DiscoverKitsQuery): string {
  const s: string = query.search ? CatalogSearchEngine.trimQuery(query.search).toLowerCase() : '';
  const br: string = query.brands ? query.brands.join(',') : '';
  const l: string = query.lines ? query.lines.join(',') : '';
  const sc: string = query.scales ? query.scales.join(',') : '';
  const sr: string = query.series ? query.series.join(',') : '';
  const ry: string = query.releaseYears ? query.releaseYears.join(',') : '';
  const cat: string = query.categories ? query.categories.join(',') : '';
  const ex: string = query.exclusivity ? query.exclusivity.join(',') : '';
  const sort: string = query.sort ? query.sort : 'likes-desc';
  const lim: number = query.limit ? query.limit : DEFAULT_CATALOG_PAGE_SIZE;
  const off: number = query.offset ? query.offset : 0;
  return `${s}|${br}|${l}|${sc}|${sr}|${ry}|${cat}|${ex}|${sort}|${lim}|${off}`;
}

export class GunplaCatalogRepository {
  static readonly instance: GunplaCatalogRepository = new GunplaCatalogRepository();

  private readonly api: VedaApiService = VedaApiService.instance;
  private readonly pageCache: BoundedLruCache<CatalogPageResult> =
    new BoundedLruCache<CatalogPageResult>(MAX_CACHED_QUERY_PAGES);

  private constructor() {}

  buildQuery(
    chipId: string,
    rawSearch: string,
    limit: number = DEFAULT_CATALOG_PAGE_SIZE,
    offset: number = 0
  ): DiscoverKitsQuery {
    const chip: CatalogFilterChip = CatalogSearchEngine.findFilterChip(chipId);
    const trimmed: string = CatalogSearchEngine.trimQuery(rawSearch);
    let singleGrade: GradeDescriptor | null = null;
    if (!chip.lines && trimmed.length > 0 && !containsFoldedWhitespace(trimmed)) {
      singleGrade = CatalogSearchEngine.resolveGradeByAlias(trimmed);
    }
    const resolvedLines: string[] | null = chip.lines
      ? chip.lines
      : (singleGrade ? [singleGrade.canonicalLineName] : null);

    return {
      search: singleGrade ? '' : trimmed,
      lines: resolvedLines,
      scales: chip.scales,
      series: chip.series,
      exclusivity: chip.exclusivity,
      sort: chip.sort,
      limit: limit,
      offset: offset
    };
  }

  async fetchCatalogPage(
    chipId: string,
    rawSearch: string,
    limit: number = DEFAULT_CATALOG_PAGE_SIZE,
    offset: number = 0,
    forceRefresh: boolean = false
  ): Promise<CatalogPageResult> {
    const query: DiscoverKitsQuery = this.buildQuery(chipId, rawSearch, limit, offset);
    const key: string = buildQueryCacheKey(query);
    if (!forceRefresh) {
      const cached: CatalogPageResult | undefined = this.pageCache.get(key);
      if (cached) {
        return cached;
      }
    }
    const res: DiscoverKitsResponse = await this.api.listKits(query);
    const indexed: IndexedCatalogKit[] = [];
    for (let i: number = 0; i < res.items.length; i++) {
      indexed.push(CatalogSearchEngine.indexKit(res.items[i], this.api.mediaResolver));
    }
    const page: CatalogPageResult = {
      items: indexed,
      totalCount: res.total_count
    };
    this.pageCache.put(key, page);
    return page;
  }

  mergePages(existing: IndexedCatalogKit[], incoming: IndexedCatalogKit[]): IndexedCatalogKit[] {
    if (existing.length === 0) {
      return incoming;
    }
    if (incoming.length === 0) {
      return existing;
    }
    const seen: Set<string> = new Set<string>();
    const merged: IndexedCatalogKit[] = [];
    for (let i: number = 0; i < existing.length; i++) {
      const item: IndexedCatalogKit = existing[i];
      if (!seen.has(item.kit.id)) {
        seen.add(item.kit.id);
        merged.push(item);
      }
    }
    for (let j: number = 0; j < incoming.length; j++) {
      const nextItem: IndexedCatalogKit = incoming[j];
      if (!seen.has(nextItem.kit.id)) {
        seen.add(nextItem.kit.id);
        merged.push(nextItem);
      }
    }
    return merged;
  }

  clearCache(): void {
    this.pageCache.clear();
  }
}
