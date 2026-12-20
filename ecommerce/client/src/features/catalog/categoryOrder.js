const categoryPriority = new Map([
  '水果生鲜', '粮油冲饮', '服饰', '数码', '个护美妆', '家居', '厨房餐具', '清洁日用',
  '肉禽蛋水产', '饮料乳品', '休闲零食', '鞋靴配饰', '家居收纳', '家用电器',
  '母婴用品', '宠物用品', '运动', '户外', '出行', '文具办公', '图书文娱',
  '玩具益智', '汽车用品', '家装五金', '园艺绿植', '礼品家饰',
].map((category, index) => [category, index]));

export function orderCategories(categories) {
  return [...(categories ?? [])].sort((a, b) =>
    (categoryPriority.get(a) ?? categoryPriority.size) - (categoryPriority.get(b) ?? categoryPriority.size));
}
