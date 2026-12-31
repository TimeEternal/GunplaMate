interface SectionLabelEntry {
  key: string;
  zh: string;
}

const EXACT_SECTION_LABELS: SectionLabelEntry[] = [
  { key: 'head', zh: '头部' },
  { key: 'body', zh: '躯干' },
  { key: 'torso', zh: '躯干' },
  { key: 'chest', zh: '胸部' },
  { key: 'waist', zh: '腰部' },
  { key: 'arms', zh: '双臂' },
  { key: 'arm', zh: '手臂' },
  { key: 'right arm', zh: '右臂' },
  { key: 'left arm', zh: '左臂' },
  { key: 'shoulders', zh: '肩甲' },
  { key: 'shoulder', zh: '肩甲' },
  { key: 'legs', zh: '双腿' },
  { key: 'leg', zh: '腿部' },
  { key: 'right leg', zh: '右腿' },
  { key: 'left leg', zh: '左腿' },
  { key: 'feet', zh: '脚部' },
  { key: 'foot', zh: '脚部' },
  { key: 'backpack', zh: '背包' },
  { key: 'back pack', zh: '背包' },
  { key: 'weapons', zh: '武器' },
  { key: 'weapon', zh: '武器' },
  { key: 'armaments', zh: '武装' },
  { key: 'shield', zh: '盾牌' },
  { key: 'wings', zh: '翼部' },
  { key: 'wing', zh: '翼部' },
  { key: 'funnels', zh: '浮游炮' },
  { key: 'bits', zh: '浮游件' },
  { key: 'gund-bits', zh: '高达浮游件' },
  { key: 'core fighter', zh: '核心战机' },
  { key: 'inner frame', zh: '骨架' },
  { key: 'frame', zh: '骨架' },
  { key: 'stand', zh: '支架' },
  { key: 'display stand', zh: '展示支架' },
  { key: 'action base', zh: '动作支架' },
  { key: 'effects', zh: '特效件' },
  { key: 'effect parts', zh: '特效件' },
  { key: 'hands', zh: '手型' },
  { key: 'hand', zh: '手型' },
  { key: 'decals', zh: '贴纸水贴' },
  { key: 'leftover', zh: '多余废件' },
  { key: 'leftovers', zh: '多余废件' },
  { key: 'other', zh: '其他部件' },
  { key: 'accessories', zh: '配件' },
  { key: 'optional', zh: '可选配件' }
];

export function translateSectionName(raw: string): string {
  const trimmed: string = raw.trim();
  if (trimmed.length === 0) {
    return '未命名部位';
  }
  const lower: string = trimmed.toLowerCase();
  for (let i: number = 0; i < EXACT_SECTION_LABELS.length; i++) {
    const entry: SectionLabelEntry = EXACT_SECTION_LABELS[i];
    if (lower === entry.key) {
      return `${entry.zh} · ${trimmed}`;
    }
  }
  // Partial keyword match for composite section names like "Right Arm Unit" or "Beam Rifle"
  if (lower.includes('head')) {
    return `头部 · ${trimmed}`;
  }
  if (lower.includes('chest') || lower.includes('torso') || lower.includes('body')) {
    return `躯干 · ${trimmed}`;
  }
  if (lower.includes('waist') || lower.includes('skirt') || lower.includes('pelvis')) {
    return `腰部 · ${trimmed}`;
  }
  if (lower.includes('arm') || lower.includes('shoulder')) {
    return `手臂 · ${trimmed}`;
  }
  if (lower.includes('leg') || lower.includes('thigh') || lower.includes('knee') || lower.includes('ankle')) {
    return `腿部 · ${trimmed}`;
  }
  if (lower.includes('foot') || lower.includes('feet')) {
    return `脚部 · ${trimmed}`;
  }
  if (lower.includes('backpack') || lower.includes('booster') || lower.includes('thruster')) {
    return `背包 · ${trimmed}`;
  }
  if (lower.includes('wing') || lower.includes('binder')) {
    return `翼部 · ${trimmed}`;
  }
  if (lower.includes('shield')) {
    return `盾牌 · ${trimmed}`;
  }
  if (lower.includes('rifle') || lower.includes('saber') || lower.includes('weapon') || lower.includes('bazooka') || lower.includes('cannon') || lower.includes('broom') || lower.includes('sword')) {
    return `武装 · ${trimmed}`;
  }
  if (lower.includes('funnel') || lower.includes('bit')) {
    return `浮游炮 · ${trimmed}`;
  }
  if (lower.includes('stand') || lower.includes('base')) {
    return `支架 · ${trimmed}`;
  }
  if (lower.includes('hand')) {
    return `手型 · ${trimmed}`;
  }
  if (lower.includes('leftover') || lower.includes('unused')) {
    return `废件 · ${trimmed}`;
  }
  return trimmed;
}

export function shortSectionZh(raw: string): string {
  const full: string = translateSectionName(raw);
  const idx: number = full.indexOf(' · ');
  if (idx > 0) {
    return full.slice(0, idx);
  }
  return full;
}
