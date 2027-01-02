import { http } from '@kit.NetworkKit';
import { BusinessError } from '@kit.BasicServicesKit';
import { AppLogger } from '../../utils/AppLogger';
import {
  AnonSignupReq,
  AnonymousAuthSession,
  DiscoverFilterOptions,
  DiscoverHomeResponse,
  DiscoverKitsQuery,
  DiscoverKitsResponse,
  KitDetail,
  KitManualPage,
  KitManualStep,
  KitSourceAsset,
  KitStructure,
  RpcDiscoverHomeReq,
  RpcDiscoverKitsReq,
  RpcKitIdReq,
  EmptyObj
} from '../../model/VedaModels';

const LOG_TAG: string = 'VedaApiService';

export const DEFAULT_VEDA_API_URL: string = 'https://wiqnzhocfdprwppkbxws.supabase.co';
export const DEFAULT_VEDA_API_KEY: string = 'sb_publishable_XSxPM2w11Lm1sUwoSGcvHw_fEjWwte7';
export const DEFAULT_VEDA_MEDIA_URL: string = 'https://wiqnzhocfdprwppkbxws.supabase.co/storage/v1/object/public';

export const DEFAULT_MEDIA_BUCKET: string = 'kit-images';
export const COVER_THUMB_WIDTH: number = 600;
export const MANUAL_THUMB_WIDTH: number = 600;
export const ORIGINAL_IMAGE_WIDTH: number = 0;

const BLOCKED_WORKERS_MEDIA_ORIGIN: string = 'https://veda-media.steepappowner.workers.dev/';
const DIRECT_SUPABASE_ORIGIN: string = 'https://wiqnzhocfdprwppkbxws.supabase.co/';
const MAX_CACHED_KITS: number = 24;

export interface MediaMirrorRule {
  sourcePrefix: string;
  targetPrefix: string;
}

const DEFAULT_MIRROR_RULES: MediaMirrorRule[] = [
  {
    sourcePrefix: BLOCKED_WORKERS_MEDIA_ORIGIN,
    targetPrefix: DIRECT_SUPABASE_ORIGIN
  }
];

/**
 * Bounded LRU cache backed by ArkTS Map insertion ordering to prevent unbounded memory growth.
 */
export class BoundedLruCache<V> {
  private readonly maxEntries: number;
  private entries: Map<string, V> = new Map<string, V>();
  private keyOrder: string[] = [];

  constructor(maxEntries: number) {
    this.maxEntries = maxEntries > 0 ? maxEntries : 1;
  }

  size(): number {
    return this.entries.size;
  }

  private touchKey(key: string): void {
    const idx: number = this.keyOrder.indexOf(key);
    if (idx >= 0) {
      this.keyOrder.splice(idx, 1);
    }
    this.keyOrder.push(key);
  }

  get(key: string): V | undefined {
    if (!this.entries.has(key)) {
      return undefined;
    }
    const val: V = this.entries.get(key) as V;
    this.touchKey(key);
    return val;
  }

  put(key: string, value: V): void {
    if (!this.entries.has(key) && this.keyOrder.length >= this.maxEntries) {
      const oldestKey: string | undefined = this.keyOrder.shift();
      if (oldestKey !== undefined) {
        this.entries.delete(oldestKey);
      }
    }
    this.entries.set(key, value);
    this.touchKey(key);
  }

  delete(key: string): void {
    if (this.entries.delete(key)) {
      const idx: number = this.keyOrder.indexOf(key);
      if (idx >= 0) {
        this.keyOrder.splice(idx, 1);
      }
    }
  }

  clear(): void {
    this.entries.clear();
    this.keyOrder = [];
  }
}

function encodeStoragePath(rawPath: string): string {
  const cleaned: string = rawPath.startsWith('/') ? rawPath.slice(1) : rawPath;
  const parts: string[] = cleaned.split('/');
  const encoded: string[] = [];
  for (let i: number = 0; i < parts.length; i++) {
    encoded.push(encodeURIComponent(parts[i]));
  }
  return encoded.join('/');
}

function toResizedWebpPath(rawPath: string, width: number): string {
  const cleaned: string = rawPath.startsWith('/') ? rawPath.slice(1) : rawPath;
  const slashIdx: number = cleaned.lastIndexOf('/');
  if (slashIdx === -1) {
    return `_w${width}/${cleaned}.webp`;
  }
  const dir: string = cleaned.slice(0, slashIdx);
  const file: string = cleaned.slice(slashIdx + 1);
  return `${dir}/_w${width}/${file}.webp`;
}

/**
 * Declarative CDN / storage media URL resolver shared across HarmonyOS views and repositories.
 */
export class MediaUrlResolver {
  static readonly defaultResolver: MediaUrlResolver = new MediaUrlResolver(
    DEFAULT_VEDA_MEDIA_URL,
    DEFAULT_MIRROR_RULES
  );

  readonly mediaBaseUrl: string;
  readonly mirrorRules: MediaMirrorRule[];

  constructor(mediaBaseUrl: string, mirrorRules: MediaMirrorRule[]) {
    this.mediaBaseUrl = mediaBaseUrl.endsWith('/')
      ? mediaBaseUrl.slice(0, mediaBaseUrl.length - 1)
      : mediaBaseUrl;
    this.mirrorRules = mirrorRules;
  }

  normalizeUrl(url: string): string {
    if (url.length === 0) {
      return '';
    }
    for (let i: number = 0; i < this.mirrorRules.length; i++) {
      const rule: MediaMirrorRule = this.mirrorRules[i];
      if (rule.sourcePrefix.length > 0 && url.startsWith(rule.sourcePrefix)) {
        return `${rule.targetPrefix}${url.slice(rule.sourcePrefix.length)}`;
      }
    }
    return url;
  }

  resolveStorageUrl(
    path: string | null | undefined,
    bucket: string = DEFAULT_MEDIA_BUCKET,
    width: number = ORIGINAL_IMAGE_WIDTH
  ): string {
    if (!path || path.length === 0) {
      return '';
    }
    if (path.startsWith('http://') || path.startsWith('https://')) {
      return this.normalizeUrl(path);
    }
    const targetPath: string = width > 0 ? toResizedWebpPath(path, width) : path;
    return `${this.mediaBaseUrl}/${encodeURIComponent(bucket)}/${encodeStoragePath(targetPath)}`;
  }

  resolveKitCoverUrl(
    coverImageUrl: string | null,
    boxArtUrl: string | null,
    width: number = COVER_THUMB_WIDTH
  ): string {
    const raw: string | null = coverImageUrl && coverImageUrl.length > 0 ? coverImageUrl : boxArtUrl;
    return this.resolveStorageUrl(raw, DEFAULT_MEDIA_BUCKET, width);
  }

  resolveKitHeroUrl(
    boxArtUrl: string | null,
    coverImageUrl: string | null,
    width: number = COVER_THUMB_WIDTH
  ): string {
    const raw: string | null = boxArtUrl && boxArtUrl.length > 0 ? boxArtUrl : coverImageUrl;
    return this.resolveStorageUrl(raw, DEFAULT_MEDIA_BUCKET, width);
  }

  resolveRunnerImageUrl(
    imagePath: string | null,
    fullImagePath: string | null = null
  ): string {
    const raw: string | null = imagePath && imagePath.length > 0 ? imagePath : fullImagePath;
    return this.resolveStorageUrl(raw, DEFAULT_MEDIA_BUCKET, ORIGINAL_IMAGE_WIDTH);
  }

  resolvePartPreviewUrl(previewImagePath: string | null): string {
    return this.resolveStorageUrl(previewImagePath, DEFAULT_MEDIA_BUCKET, ORIGINAL_IMAGE_WIDTH);
  }
}

export function normalizeMediaUrl(url: string): string {
  return MediaUrlResolver.defaultResolver.normalizeUrl(url);
}

const KIT_DETAIL_SELECT: string = [
  'id',
  'name',
  'slug',
  'release_date',
  'barcode',
  'kit_number',
  'mobile_suit_code',
  'dalong_url',
  'cover_image_url',
  'box_art_url',
  'is_verified',
  'option_parts',
  'p_bandai',
  'gundam_base',
  'library_count',
  'like_count',
  'total_parts_count',
  'total_pieces_count',
  'runner_count',
  'section_count',
  'sections_incomplete',
  'kit_images(storage_path,display_order,width,height,kind)',
  'kit_retail_prices(currency,amount)',
  'product_line:product_lines(id,name,scale,short_name,brand:brands(id,name))',
  'series:series(name)'
].join(',');

const KIT_SOURCE_ASSETS_SELECT: string = [
  'id',
  'kit_id',
  'asset_kind',
  'bucket',
  'path',
  'width',
  'height',
  'page_number',
  'display_order',
  'source',
  'source_url'
].join(',');

const KIT_MANUAL_STEPS_SELECT: string = [
  'id',
  'kit_id',
  'step_number',
  'section_id',
  'manual_section_id',
  'manual_section_name',
  'page_number',
  'region',
  'image_url',
  'source_image_url',
  'part_ids',
  'manual_parts',
  'note'
].join(',');

export interface ApiHeaders {
  apikey: string;
  'content-type'?: string;
  'content-profile'?: string;
  'accept-profile'?: string;
  accept?: string;
  authorization?: string;
}

export class VedaApiError extends Error {
  status: number;
  url: string;
  detail: string;

  constructor(message: string, status: number, url: string, detail: string) {
    super(message);
    this.name = 'VedaApiError';
    this.status = status;
    this.url = url;
    this.detail = detail;
  }
}

export interface KitBundleCache {
  detail: KitDetail | null;
  structure: KitStructure | null;
  steps: KitManualStep[] | null;
  pages: KitManualPage[] | null;
}

export class VedaApiService {
  static readonly instance: VedaApiService = new VedaApiService();

  readonly baseUrl: string = DEFAULT_VEDA_API_URL;
  readonly apiKey: string = DEFAULT_VEDA_API_KEY;
  readonly mediaBaseUrl: string = DEFAULT_VEDA_MEDIA_URL;
  readonly mediaResolver: MediaUrlResolver = MediaUrlResolver.defaultResolver;
  readonly timeoutMs: number = 15000;

  private accessToken: string = '';
  private anonUserId: string = '';
  private authInFlight: Promise<string> | null = null;
  private kitCache: BoundedLruCache<KitBundleCache> = new BoundedLruCache<KitBundleCache>(MAX_CACHED_KITS);

  private constructor() {}

  getMediaUrl(
    path: string | null | undefined,
    bucket: string = DEFAULT_MEDIA_BUCKET,
    width: number = ORIGINAL_IMAGE_WIDTH
  ): string {
    return this.mediaResolver.resolveStorageUrl(path, bucket, width);
  }

  private getOrCreateCache(kitId: string): KitBundleCache {
    const existing: KitBundleCache | undefined = this.kitCache.get(kitId);
    if (existing) {
      return existing;
    }
    const created: KitBundleCache = {
      detail: null,
      structure: null,
      steps: null,
      pages: null
    };
    this.kitCache.put(kitId, created);
    return created;
  }

  clearKitCache(kitId: string): void {
    this.kitCache.delete(kitId);
  }

  async ensureAnonymousSession(forceRefresh: boolean = false): Promise<string> {
    if (!forceRefresh && this.accessToken.length > 0) {
      return this.accessToken;
    }
    if (!forceRefresh && this.authInFlight) {
      return await this.authInFlight;
    }
    const task: Promise<string> = this.performAnonymousSignup();
    this.authInFlight = task;
    try {
      return await task;
    } finally {
      if (this.authInFlight === task) {
        this.authInFlight = null;
      }
    }
  }

  private async performAnonymousSignup(): Promise<string> {
    const url: string = `${this.baseUrl}/auth/v1/signup`;
    const bodyObj: AnonSignupReq = {
      data: {} as EmptyObj,
      gotrue_meta_security: {} as EmptyObj
    };
    const headers: ApiHeaders = {
      apikey: this.apiKey,
      'content-type': 'application/json',
      authorization: `Bearer ${this.apiKey}`
    };
    AppLogger.info(LOG_TAG, 'Requesting anonymous session');
    const text: string = await this.executeHttp(url, http.RequestMethod.POST, headers, JSON.stringify(bodyObj));
    const session: AnonymousAuthSession = JSON.parse(text) as AnonymousAuthSession;
    if (!session.access_token || session.access_token.length === 0) {
      throw new VedaApiError('Anonymous signup did not return access_token', 500, url, text.slice(0, 300));
    }
    this.accessToken = session.access_token;
    if (session.user && session.user.id) {
      this.anonUserId = session.user.id;
    }
    AppLogger.info(LOG_TAG, 'Anonymous session ready');
    return this.accessToken;
  }

  async getDiscoverHome(shelfLimit: number = 12): Promise<DiscoverHomeResponse> {
    const req: RpcDiscoverHomeReq = { p_shelf_limit: shelfLimit };
    const text: string = await this.rpcRaw('get_discover_home', JSON.stringify(req), '', false);
    return JSON.parse(text) as DiscoverHomeResponse;
  }

  async getFilterOptions(): Promise<DiscoverFilterOptions> {
    const empty: EmptyObj = {};
    const text: string = await this.rpcRaw('get_discover_filter_options', JSON.stringify(empty), '', false);
    return JSON.parse(text) as DiscoverFilterOptions;
  }

  async listKits(query: DiscoverKitsQuery): Promise<DiscoverKitsResponse> {
    const req: RpcDiscoverKitsReq = {
      p_search: query.search ? query.search : '',
      p_brands: query.brands ? query.brands : null,
      p_lines: query.lines ? query.lines : null,
      p_scales: query.scales ? query.scales : null,
      p_series: query.series ? query.series : null,
      p_release_years: query.releaseYears ? query.releaseYears : null,
      p_categories: query.categories ? query.categories : null,
      p_exclusivity: query.exclusivity ? query.exclusivity : null,
      p_sort: query.sort ? query.sort : 'trending',
      p_limit: query.limit ? query.limit : 20,
      p_offset: query.offset ? query.offset : 0
    };
    if (this.anonUserId.length > 0) {
      req.p_user_id = this.anonUserId;
    }
    const text: string = await this.rpcRaw('get_discover_kits', JSON.stringify(req), '', false);
    return JSON.parse(text) as DiscoverKitsResponse;
  }

  async getKitDetail(kitId: string, useCache: boolean = true): Promise<KitDetail> {
    const cache: KitBundleCache = this.getOrCreateCache(kitId);
    if (useCache && cache.detail) {
      return cache.detail;
    }
    const url: string = `${this.baseUrl}/rest/v1/kits?select=${encodeURIComponent(KIT_DETAIL_SELECT)}&id=eq.${encodeURIComponent(kitId)}`;
    const headers: ApiHeaders = {
      apikey: this.apiKey,
      accept: 'application/vnd.pgrst.object+json',
      'accept-profile': 'public'
    };
    const text: string = await this.executeHttp(url, http.RequestMethod.GET, headers, '');
    const detail: KitDetail = JSON.parse(text) as KitDetail;
    cache.detail = detail;
    return detail;
  }

  async getKitManualPages(kitId: string, useCache: boolean = true): Promise<KitManualPage[]> {
    const cache: KitBundleCache = this.getOrCreateCache(kitId);
    if (useCache && cache.pages) {
      return cache.pages;
    }
    const url: string = `${this.baseUrl}/rest/v1/kit_source_assets?select=${encodeURIComponent(KIT_SOURCE_ASSETS_SELECT)}&kit_id=eq.${encodeURIComponent(kitId)}&order=asset_kind.asc,display_order.asc`;
    const headers: ApiHeaders = {
      apikey: this.apiKey,
      'accept-profile': 'public'
    };
    const text: string = await this.executeHttp(url, http.RequestMethod.GET, headers, '');
    const assets: KitSourceAsset[] = JSON.parse(text) as KitSourceAsset[];
    const pages: KitManualPage[] = [];
    for (let i: number = 0; i < assets.length; i++) {
      const asset: KitSourceAsset = assets[i];
      if (asset.asset_kind === 'manual_page_image') {
        const page: KitManualPage = {
          id: asset.id,
          kit_id: asset.kit_id,
          bucket: asset.bucket,
          path: asset.path,
          width: asset.width,
          height: asset.height,
          page_number: asset.page_number,
          display_order: asset.display_order,
          url: this.getMediaUrl(asset.path, asset.bucket, ORIGINAL_IMAGE_WIDTH),
          thumbnailUrl: this.getMediaUrl(asset.path, asset.bucket, MANUAL_THUMB_WIDTH)
        };
        pages.push(page);
      }
    }
    pages.sort((a: KitManualPage, b: KitManualPage): number => {
      const ka: number = a.page_number !== null ? a.page_number : a.display_order;
      const kb: number = b.page_number !== null ? b.page_number : b.display_order;
      return ka - kb;
    });
    cache.pages = pages;
    return pages;
  }

  async getKitStructure(kitId: string, useCache: boolean = true): Promise<KitStructure> {
    const cache: KitBundleCache = this.getOrCreateCache(kitId);
    if (useCache && cache.structure) {
      return cache.structure;
    }
    const req: RpcKitIdReq = { p_kit_id: kitId };
    const text: string = await this.rpcWithAnonRetry('get_kit_structure', JSON.stringify(req), '');
    const structure: KitStructure = JSON.parse(text) as KitStructure;
    cache.structure = structure;
    return structure;
  }

  async getKitManualSteps(kitId: string, useCache: boolean = true): Promise<KitManualStep[]> {
    const cache: KitBundleCache = this.getOrCreateCache(kitId);
    if (useCache && cache.steps) {
      return cache.steps;
    }
    const req: RpcKitIdReq = { p_kit_id: kitId };
    const qs: string = `select=${encodeURIComponent(KIT_MANUAL_STEPS_SELECT)}`;
    const text: string = await this.rpcWithAnonRetry('get_kit_manual_steps', JSON.stringify(req), qs);
    const steps: KitManualStep[] = JSON.parse(text) as KitManualStep[];
    steps.sort((a: KitManualStep, b: KitManualStep): number => {
      const sa: number = a.step_number !== null ? a.step_number : 999999;
      const sb: number = b.step_number !== null ? b.step_number : 999999;
      return sa - sb;
    });
    cache.steps = steps;
    return steps;
  }

  private async rpcWithAnonRetry(fnName: string, bodyJson: string, queryString: string): Promise<string> {
    await this.ensureAnonymousSession(false);
    try {
      return await this.rpcRaw(fnName, bodyJson, queryString, true);
    } catch (e) {
      if (e instanceof VedaApiError && e.status === 401) {
        AppLogger.info(LOG_TAG, 'JWT expired for %{public}s, refreshing anon session', fnName);
        await this.ensureAnonymousSession(true);
        return await this.rpcRaw(fnName, bodyJson, queryString, true);
      }
      throw e as Error;
    }
  }

  private async rpcRaw(fnName: string, bodyJson: string, queryString: string, useAccessToken: boolean): Promise<string> {
    const suffix: string = queryString.length > 0 ? `?${queryString}` : '';
    const url: string = `${this.baseUrl}/rest/v1/rpc/${fnName}${suffix}`;
    const headers: ApiHeaders = {
      apikey: this.apiKey,
      'content-type': 'application/json',
      'content-profile': 'public'
    };
    if (useAccessToken && this.accessToken.length > 0) {
      headers.authorization = `Bearer ${this.accessToken}`;
    }
    return await this.executeHttp(url, http.RequestMethod.POST, headers, bodyJson);
  }

  private async executeHttp(
    url: string,
    method: http.RequestMethod,
    headers: ApiHeaders,
    body: string
  ): Promise<string> {
    const httpRequest: http.HttpRequest = http.createHttp();
    try {
      const options: http.HttpRequestOptions = {
        method: method,
        header: headers,
        expectDataType: http.HttpDataType.STRING,
        connectTimeout: this.timeoutMs,
        readTimeout: this.timeoutMs
      };
      if (method === http.RequestMethod.POST && body.length > 0) {
        options.extraData = body;
      }
      const response: http.HttpResponse = await httpRequest.request(url, options);
      const status: number = response.responseCode;
      const text: string = typeof response.result === 'string' ? response.result : JSON.stringify(response.result);
      if (status < 200 || status >= 300) {
        AppLogger.error(LOG_TAG, 'HTTP %{public}d for %{public}s', status, url);
        throw new VedaApiError(
          `请求失败 (${status})`,
          status,
          url,
          text.slice(0, 400)
        );
      }
      return text;
    } catch (err) {
      if (err instanceof VedaApiError) {
        throw err;
      }
      const bErr: BusinessError = err as BusinessError;
      AppLogger.error(LOG_TAG, 'HTTP error %{public}d: %{public}s', bErr.code, bErr.message);
      throw new VedaApiError(
        bErr.message ? bErr.message : '网络连接异常，请检查网络后重试',
        bErr.code ? bErr.code : 0,
        url,
        bErr.message ? bErr.message : ''
      );
    } finally {
      httpRequest.destroy();
    }
  }
}
