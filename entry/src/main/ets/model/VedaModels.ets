export interface DiscoverBrandRef {
  id?: string;
  name: string;
}

export interface DiscoverProductLineRef {
  id?: string;
  name: string;
  scale: string | null;
  short_name: string | null;
  brand: DiscoverBrandRef | null;
}

export interface DiscoverSeriesRef {
  name: string;
}

export interface DiscoverKitSummary {
  id: string;
  name: string;
  series: DiscoverSeriesRef | null;
  barcode: string | null;
  p_bandai: boolean;
  gundam_base: boolean;
  option_parts: boolean;
  created_at: string;
  updated_at: string;
  release_date: string | null;
  in_library: boolean;
  like_count: number;
  box_art_url: string | null;
  cover_image_url: string | null;
  total_parts_count: number;
  sections_count?: number;
  product_line: DiscoverProductLineRef | null;
}

export interface DiscoverHomeTotals {
  kits: number;
  brands: number;
  grades: number;
  series: number;
}

export interface DiscoverHomeResponse {
  featured: DiscoverKitSummary | null;
  trending: DiscoverKitSummary[];
  new: DiscoverKitSummary[];
  totals: DiscoverHomeTotals;
  total_count: number;
}

export interface DiscoverFilterOptions {
  lines: string[];
  brands: string[];
  scales: string[];
  series: string[];
  release_years: number[];
}

export interface DiscoverKitsQuery {
  search?: string;
  brands?: string[] | null;
  lines?: string[] | null;
  scales?: string[] | null;
  series?: string[] | null;
  releaseYears?: number[] | null;
  categories?: string[] | null;
  exclusivity?: string[] | null;
  sort?: string;
  limit?: number;
  offset?: number;
}

export interface DiscoverKitsResponse {
  items: DiscoverKitSummary[];
  total_count: number;
}

export interface KitImage {
  storage_path: string;
  display_order: number;
  width: number | null;
  height: number | null;
  kind: string;
}

export interface KitRetailPrice {
  currency: string;
  amount: number;
}

export interface KitDetail {
  id: string;
  name: string;
  slug: string | null;
  release_date: string | null;
  barcode: string | null;
  kit_number: string | null;
  mobile_suit_code: string | null;
  dalong_url: string | null;
  cover_image_url: string | null;
  box_art_url: string | null;
  is_verified: boolean;
  option_parts: boolean;
  p_bandai: boolean;
  gundam_base: boolean;
  library_count: number;
  like_count: number;
  total_parts_count: number;
  total_pieces_count: number;
  runner_count: number;
  section_count: number;
  sections_incomplete: boolean;
  kit_images: KitImage[];
  kit_retail_prices: KitRetailPrice[];
  product_line: DiscoverProductLineRef | null;
  series: DiscoverSeriesRef | null;
}

export interface KitSourceAsset {
  id: string;
  kit_id: string;
  asset_kind: string;
  bucket: string;
  path: string;
  width: number | null;
  height: number | null;
  page_number: number | null;
  display_order: number;
  source: string | null;
  source_url: string | null;
}

export interface KitManualPage {
  id: string;
  kit_id: string;
  bucket: string;
  path: string;
  width: number | null;
  height: number | null;
  page_number: number | null;
  display_order: number;
  url: string;
  thumbnailUrl: string;
}

export interface KitRunner {
  id: string;
  kit_id: string;
  kind: string;
  label: string;
  color: string | null;
  material: string | null;
  copies: number | null;
  image_path: string | null;
  full_image_path: string | null;
  image_width: number | null;
  image_height: number | null;
}

export interface KitRunnerRegion {
  x: number;
  y: number;
  w: number;
  h: number;
  number: string;
  source_part_id?: number;
}

export interface KitSectionPart {
  id: string;
  label: string;
  note: string | null;
  source: string | null;
  quantity: number;
  runner_id: string | null;
  section_id: string;
  subsection_id: string | null;
  runner_part_id: string | null;
  runner_regions: KitRunnerRegion[];
  preview_image_path: string | null;
}

export interface KitSection {
  id: string;
  name: string;
  icon: string | null;
  display_order?: number;
  is_leftover?: boolean;
  is_optional?: boolean;
  parts: KitSectionPart[];
}

export interface KitStructure {
  runners: KitRunner[];
  sections: KitSection[];
  leftover_parts?: KitSectionPart[];
}

export interface ManualStepRegion {
  x: number;
  y: number;
  w: number;
  h: number;
}

export interface KitManualPartRef {
  id: string;
  number: string;
  quantity: number;
  runner_id: string | null;
  kit_part_id: string | null;
}

export interface KitManualStep {
  id: string;
  kit_id: string;
  step_number: number | null;
  section_id: string | null;
  manual_section_id: string | null;
  manual_section_name: string | null;
  page_number: number | null;
  region: ManualStepRegion | null;
  image_url: string | null;
  source_image_url: string | null;
  part_ids: string[] | null;
  manual_parts: KitManualPartRef[] | null;
  note: string | null;
}

export interface AnonymousAuthUser {
  id: string;
  is_anonymous?: boolean;
}

export interface AnonymousAuthSession {
  access_token: string;
  refresh_token?: string;
  expires_in?: number;
  token_type?: string;
  user?: AnonymousAuthUser;
}

// Concrete RPC request payload interfaces (strict ArkTS 1.1)
export interface EmptyObj {}

export interface AnonSignupReq {
  data: EmptyObj;
  gotrue_meta_security: EmptyObj;
}

export interface RpcDiscoverHomeReq {
  p_shelf_limit: number;
}

export interface RpcDiscoverKitsReq {
  p_search: string;
  p_brands: string[] | null;
  p_lines: string[] | null;
  p_scales: string[] | null;
  p_series: string[] | null;
  p_release_years: number[] | null;
  p_categories: string[] | null;
  p_exclusivity: string[] | null;
  p_sort: string;
  p_limit: number;
  p_offset: number;
  p_user_id?: string;
}

export interface RpcKitIdReq {
  p_kit_id: string;
}

// Navigation params
export interface NavKitParam {
  kitId: string;
  kitName: string;
  lineShortName: string;
  coverUrl: string;
}

export interface WorkbenchRouteParam {
  kitId: string;
  kitName: string;
  lineShortName: string;
  coverUrl: string;
  initialSectionId?: string;
  initialMode?: string; // 'steps' | 'sections' | 'pages'
}

// Resolved part view model combining structure part + runner label for display
export interface ResolvedPartItem {
  part: KitSectionPart;
  runnerLabel: string;
  displayCode: string; // e.g. "A-17"
  quantity: number;
  sectionName: string;
}

export interface RunnerShortcutChip {
  runnerId: string;
  runnerLabel: string;
  count: number;
  uncutCount: number;
}

export interface RunnerStats {
  runnerId: string;
  total: number;
  cut: number;
  remaining: number;
}

export interface SectionStats {
  sectionId: string;
  total: number;
  cut: number;
  remaining: number;
}

export interface PersistedKitRecordJson {
  kitId: string;
  kitName: string;
  lineShortName: string;
  coverUrl: string;
  totalParts: number;
  totalSteps: number;
  totalPages: number;
  cutPartIds: string[];
  currentStepIndex: number;
  currentPageIndex: number;
  currentSectionId: string;
  elapsedSeconds: number;
  lastOpenedAt: number;
}

export interface PersistedSettingsJson {
  isDarkMode: boolean;
  isLeftHanded: boolean;
  autoKeepScreenOn: boolean;
  hapticsEnabled: boolean;
}
