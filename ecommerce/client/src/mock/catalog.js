const images = ['/visuals/headphones-photo.jpg', '/visuals/backpack-photo.jpg', '/visuals/lamp-photo.jpg', '/visuals/sneaker-photo.jpg', '/visuals/cup-photo.jpg'];

const oldImages = ['/visuals/product.svg', '/visuals/bag.svg', '/visuals/lamp.svg', '/visuals/shoe.svg', '/visuals/cup.svg'];

export const products = Array.from({
  length: 15
}, (_, i) => ({
  id: i + 1,
  name: ['静听 · 无线降噪耳机', '远行 · 城市轻量背包', '留白 · 桌面阅读灯', '漫步 · 舒适运动鞋', '日常 · 陶瓷手冲杯'][i % 5],
  price: [399, 259, 189, 329, 89][i % 5],
  category: ['数码', '出行', '家居', '运动', '家居'][i % 5],
  tags: ['设计', '日常'],
  description: '以简洁的设计，回应日常的需要。精心选择材质，在功能与美感之间找到恰好的平衡。',
  merchantId: 2,
  merchant: '栖物设计商店',
  imageUrl: images[i % images.length],
  status: i === 14 ? 'OFF_SHELF' : 'ON_SHELF'
}));

export function refreshSeedImage(item) {
  const seed = products.find(product => product.id === item.id && product.name === item.name);
  if (!seed) return;
  const previousImage = oldImages[(seed.id - 1) % oldImages.length];
  if (item.imageUrl === previousImage || item.imageUrl === '/visuals/product.svg') item.imageUrl = seed.imageUrl;
}

export const categories = ['数码', '出行', '家居', '运动'];
export const tags = ['设计', '日常', '轻量', '无线'];
